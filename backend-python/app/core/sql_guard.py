import sqlglot
from sqlglot import exp
from sqlglot.errors import ParseError
import re


class SQLGuardError(ValueError):
    """SQL 安全校验失败。"""


MAX_RESULT_ROWS = 500

ALLOWED_QUERY_TYPES = (
    exp.Select,
    exp.Union,
    exp.Intersect,
    exp.Except,
)

BLOCKED_NODE_NAMES = {
    "Insert",
    "Update",
    "Delete",
    "Drop",
    "TruncateTable",
    "Alter",
    "Create",
    "Command",
    "Merge",
    "Grant",
    "Revoke",
    "Set",
    "Use",
    "Into",
    "Lock",
    "Attach",
    "Detach",
    "Pragma",
    "Copy",
    "Transaction",
    "Commit",
    "Rollback",
}

BLOCKED_DATABASE_NAMES = {
    "information_schema",
    "mysql",
    "performance_schema",
    "sys",
}

BLOCKED_FUNCTION_NAMES = {
    "SLEEP",
    "BENCHMARK",
    "GET_LOCK",
    "RELEASE_LOCK",
    "RELEASE_ALL_LOCKS",
    "LOAD_FILE",
    "MASTER_POS_WAIT",
    "SOURCE_POS_WAIT",
    "WAIT_FOR_EXECUTED_GTID_SET",
    "LAST_INSERT_ID",
}

ALLOWED_FUNCTION_NAMES = {
    # 聚合函数
    "COUNT",
    "SUM",
    "AVG",
    "MIN",
    "MAX",

    # 空值处理
    "COALESCE",
    "IFNULL",
    "NULLIF",

    # 数值函数
    "ABS",
    "ROUND",
    "CEIL",
    "CEILING",
    "FLOOR",
    "TRUNCATE",
    "MOD",
    "POWER",
    "SQRT",

    # 字符串函数
    "CONCAT",
    "CONCAT_WS",
    "LOWER",
    "LCASE",
    "UPPER",
    "UCASE",
    "LENGTH",
    "CHAR_LENGTH",
    "CHARACTER_LENGTH",
    "SUBSTRING",
    "SUBSTR",
    "LEFT",
    "RIGHT",
    "TRIM",
    "LTRIM",
    "RTRIM",
    "REPLACE",

    # 日期函数
    "DATE",
    "DATE_FORMAT",
    "STR_TO_DATE",
    "YEAR",
    "MONTH",
    "DAY",
    "HOUR",
    "MINUTE",
    "SECOND",
    "CURDATE",
    "NOW",
    "DATE_ADD",
    "DATE_SUB",
    "DATEDIFF",
    "TIMESTAMPDIFF",

    # 其他常用函数
    "GREATEST",
    "LEAST",

    # SQLGlot 日期函数内部 AST 名称
    "TIME_TO_STR",
    "CURRENT_DATE",
    "TS_OR_DS_TO_TIMESTAMP",
    "TS_OR_DS_TO_DATE",

    # 类型转换与条件表达式
    "CAST",
    "IF",
    "CASE",

    # JSON 查询函数
    "JSON_EXTRACT",
}

def _apply_max_result_limit(tree: exp.Expression) -> None:
    """确保顶层查询最多返回 500 行。"""

    limit = tree.args.get("limit")

    # 没有 LIMIT 时，自动添加 LIMIT 500
    if limit is None:
        tree.set(
            "limit",
            exp.Limit(expression=exp.Literal.number(MAX_RESULT_ROWS)),
        )
        return

    expression = limit.expression

    # 已有数值限制且不超过 500 时，保留原值
    if isinstance(expression, exp.Literal) and not expression.is_string:
        try:
            current_rows = int(expression.this)
        except (TypeError, ValueError):
            current_rows = None

        if current_rows is not None and 0 <= current_rows <= MAX_RESULT_ROWS:
            return

    # 超过 500 或无法安全识别原限制值时，统一限制为 500
    limit.set(
        "expression",
        exp.Literal.number(MAX_RESULT_ROWS),
    )


def validate_readonly_query(
    sql: str,
    dialect: str = "mysql",
) -> str:
    """校验 SQL，只允许单条只读查询通过，并限制最大返回行数。"""

    if not isinstance(sql, str) or not sql.strip():
        raise SQLGuardError("SQL 不能为空")

    # 禁止 MySQL / MariaDB 可执行注释
    if re.search(r"/\*(?:!|M!)", sql, flags=re.IGNORECASE):
        raise SQLGuardError("禁止使用 MySQL/MariaDB 可执行注释")

    try:
        statements = [
            statement
            for statement in sqlglot.parse(sql, read=dialect)
            if statement is not None
        ]
    except ParseError as exc:
        raise SQLGuardError(f"SQL 解析失败：{exc}") from exc

    if len(statements) != 1:
        raise SQLGuardError("只允许执行一条 SQL 语句")

    tree = statements[0]

    if not isinstance(tree, ALLOWED_QUERY_TYPES):
        raise SQLGuardError("禁止执行非查询语句")

    # 检查整棵 AST，拦截危险操作和危险函数
    for node in tree.walk():

        # 禁止访问 MySQL 系统数据库
        if isinstance(node, exp.Table):
            database_name = node.db.lower()

            if database_name in BLOCKED_DATABASE_NAMES:
                raise SQLGuardError(
                    f"禁止访问系统数据库：{database_name}"
                )

        # 禁止读取 MySQL 用户变量
        if isinstance(node, exp.Parameter):
            raise SQLGuardError("禁止在只读查询中读取用户变量")

        # 禁止读取 MySQL 系统变量
        if isinstance(node, exp.SessionParameter):
            raise SQLGuardError("禁止在只读查询中读取系统变量")

        # 禁止修改用户变量
        if isinstance(node, exp.PropertyEQ):
            raise SQLGuardError("禁止在只读查询中执行变量赋值")

        # 禁止执行危险 SQL 节点
        node_name = type(node).__name__

        if node_name in BLOCKED_NODE_NAMES:
            raise SQLGuardError(
                f"检测到禁止的 SQL 节点：{node_name}"
            )

        # 禁止调用带数据库限定名的函数
        if (
                isinstance(node, exp.Dot)
                and isinstance(node.expression, exp.Func)
        ):
            raise SQLGuardError(
                "禁止调用带数据库限定名的 SQL 函数"
            )

        # 检查函数黑名单和白名单（sqlglot 30.x 中 exp.And/exp.Or 等逻辑连接符继承自 exp.Func，需排除避免误杀多条件查询）
        if isinstance(node, exp.Func) and not isinstance(node, exp.Connector):

            if isinstance(node, exp.Anonymous):
                function_name = node.name.upper()
            else:
                function_name = node.sql_name().upper()

            if function_name in BLOCKED_FUNCTION_NAMES:
                raise SQLGuardError(
                    f"检测到禁止的 SQL 函数：{function_name}"
                )

            if function_name not in ALLOWED_FUNCTION_NAMES:
                raise SQLGuardError(
                    f"SQL 函数不在允许列表中：{function_name}"
                )

    # 通过安全校验后，再修改顶层查询的 LIMIT
    _apply_max_result_limit(tree)

    return tree.sql(dialect=dialect)