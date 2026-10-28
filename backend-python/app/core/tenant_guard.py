from typing import Mapping

import sqlglot
from sqlglot import exp
from app.core.sql_guard import SQLGuardError, validate_readonly_query


def inject_tenant_filter(
        sql:str,
        tenant_id:str,
        table_tenant_flags:Mapping[str, bool],
        dialect:str="mysql"
)->str:
    """
        为单表查询注入租户条件。

        table_tenant_flags 来自可信的表结构元数据：
        True  表示该表包含 tenant_id 字段；
        False 表示该表不需要租户条件。

        tenant_id 必须来自经过认证的用户上下文，
        不能直接采用用户请求中自行填写的值。
    """

    if not isinstance(tenant_id, str) or not tenant_id.strip():
        raise SQLGuardError("tenant_id 不能为空")

    if not isinstance(table_tenant_flags, Mapping):
        raise SQLGuardError("表租户隔离元数据格式错误")

    if not table_tenant_flags:
        raise SQLGuardError("缺少表租户隔离元数据")

    # 检查元数据格式，并统一表名大小写
    normalized_flags = {}

    for table_name,has_tenant_column in table_tenant_flags.items():
        if (
                not isinstance(table_name, str)
                or not table_name.strip()
                or not isinstance(has_tenant_column, bool)
        ):
            raise SQLGuardError("表租户隔离元数据格式错误")

        normalized_flags[table_name.strip().casefold()] = has_tenant_column

        # 先执行已有的 SQL 安全校验
        safe_sql = validate_readonly_query(sql, dialect=dialect)
        tree = sqlglot.parse_one(safe_sql, read=dialect)

        # 暂时只支持单个 SELECT、单张表的简单查询
        selects = list(tree.find_all(exp.Select))
        tables = list(tree.find_all(exp.Table))

        has_join = next(tree.find_all(exp.Join), None) is not None
        has_subquery = next(tree.find_all(exp.Subquery), None) is not None
        has_cte = tree.find(exp.CTE) is not None

        if (
                not isinstance(tree, exp.Select)
                or len(selects) != 1
                or len(tables) != 1
                or has_join
                or has_subquery
                or has_cte
        ):
            raise SQLGuardError(
                "当前版本仅支持单表 SELECT，暂不支持 JOIN、子查询或 CTE"
            )

        table = tables[0]
        table_name = table.name.casefold()

        # 未知表不能默认跳过租户校验
        if table_name not in normalized_flags:
            raise SQLGuardError(f"缺少表 {table.name} 的租户隔离元数据")

        # 只有元数据确认包含 tenant_id 的表才注入条件
        if normalized_flags[table_name]:
            # 有表别名时使用别名，避免引用错误
            qualifier = table.alias_or_name

            tenant_condition = exp.column(
                "tenant_id",
                table=qualifier,
            ).eq(
                exp.Literal.string(tenant_id.strip())
            )

            # 与原 WHERE 条件通过 AND 组合
            tree.where(
                tenant_condition,
                append=True,
                copy=False,
            )

        return tree.sql(dialect=dialect)