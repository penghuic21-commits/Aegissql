from collections.abc import Mapping

import sqlglot
from sqlglot import exp

from app.core.sql_guard import (
    SQLGuardError,
    validate_readonly_query,
)


def inject_tenant_filter(
    sql: str,
    tenant_id: str,
    table_access_types: Mapping[str, bool],
    dialect: str = "mysql",
) -> str:
    """
    为单条 SELECT 查询注入租户条件。

    支持：
    - 单表查询
    - INNER JOIN
    - LEFT JOIN / LEFT OUTER JOIN

    暂不支持右连接、全连接、子查询和 CTE。

    table_access_types 必须来自可信的数据库元数据。
    tenant_id 必须来自经过认证的用户上下文。
    """

    if not isinstance(tenant_id, str) or not tenant_id.strip():
        raise SQLGuardError("tenant_id 不能为空")

    if not isinstance(table_access_types, Mapping):
        raise SQLGuardError("表租户隔离元数据格式错误")

    if not table_access_types:
        raise SQLGuardError("缺少表租户隔离元数据")

    # 校验并规范化可信的表结构元数据
    normalized_types = {}

    for name, access_type in table_access_types.items():
        if (
                not isinstance(name, str)
                or not name.strip()
                or not isinstance(access_type, str)
                or access_type not in ("TENANT", "GLOBAL")
        ):
            raise SQLGuardError("表访问类型元数据格式错误")

        key = name.strip().casefold()

        if key in normalized_types:
            raise SQLGuardError(f"表元数据存在重复名称：{name}")

        normalized_types[key] = access_type

    # 先执行只读校验及最大行数限制
    safe_sql = validate_readonly_query(sql, dialect=dialect)
    tree = sqlglot.parse_one(safe_sql, read=dialect)

    # 暂时只处理单条 SELECT，不处理 CTE 和子查询
    if not isinstance(tree, exp.Select):
        raise SQLGuardError("只支持 SELECT 查询")

    if tree.find(exp.CTE) is not None:
        raise SQLGuardError("暂不支持 CTE 查询")

    if tree.find(exp.Subquery) is not None:
        raise SQLGuardError("暂不支持子查询")

    from_clause = tree.args.get("from_")

    if (
        from_clause is None
        or not isinstance(from_clause.this, exp.Table)
        or from_clause.expressions
    ):
        raise SQLGuardError("仅支持从单张基础表开始的查询")

    root_table = from_clause.this
    joins = tree.args.get("joins") or []

    # JOIN 目标必须都是基础表，暂不支持派生表等结构
    tables = [root_table]

    for join in joins:
        if not isinstance(join.this, exp.Table):
            raise SQLGuardError("JOIN 暂时只支持基础表")

        # 只允许普通 INNER JOIN 和 LEFT JOIN
        side = (join.args.get("side") or "").upper()
        kind = (join.args.get("kind") or "").upper()
        method = join.args.get("method")

        supported = (
            side == ""
            and kind in ("", "INNER")
        ) or (
            side == "LEFT"
            and kind in ("", "OUTER")
        )

        if not supported or method is not None:
            raise SQLGuardError(
                "当前仅支持 INNER JOIN 和 LEFT JOIN"
            )

        # 必须使用 ON；暂不支持 USING 或无条件连接
        if join.args.get("using") or join.args.get("on") is None:
            raise SQLGuardError("JOIN 必须具有明确的 ON 条件")

        tables.append(join.this)

    # 防止遗漏复杂 FROM 结构中的表
    all_tables = list(tree.find_all(exp.Table))

    if len(all_tables) != len(tables):
        raise SQLGuardError("检测到暂不支持的表引用结构")

    # 同一查询中的表别名必须唯一
    aliases = [table.alias_or_name.casefold() for table in tables]

    if len(aliases) != len(set(aliases)):
        raise SQLGuardError("查询中存在重复表名或表别名")

    # 校验所有表都有可信元数据，避免未知表绕过权限检查
    for table in tables:
        table_key = table.name.casefold()

        if table_key not in normalized_types:
            raise SQLGuardError(
                f"缺少表 {table.name} 的租户隔离元数据"
            )

    tenant_value = tenant_id.strip()

    # 主表：只有 TENANT 类型才注入 WHERE 条件
    if normalized_types[root_table.name.casefold()] == "TENANT":
        condition = exp.column(
            "tenant_id",
            table=root_table.alias_or_name,
        ).eq(exp.Literal.string(tenant_value))

        tree.where(condition, append=True, copy=False)

    # JOIN 表：只有 TENANT 类型才注入 ON 条件
    for join in joins:
        table = join.this

        if normalized_types[table.name.casefold()] != "TENANT":
            continue

        condition = exp.column(
            "tenant_id",
            table=table.alias_or_name,
        ).eq(exp.Literal.string(tenant_value))

        join.set(
            "on",
            exp.and_(
                join.args["on"].copy(),
                condition,
            ),
        )

    return tree.sql(dialect=dialect)