import sqlglot
from sqlglot import exp
from sqlglot.errors import ParseError


class SQLGuardError(ValueError):
    """SQL 安全校验失败。"""


# 允许的顶层查询类型
ALLOWED_QUERY_TYPES = (
    exp.Select,
    exp.Union,
    exp.Intersect,
    exp.Except,
)

# 禁止出现的危险 AST 节点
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


def validate_readonly_query(
    sql: str,
    dialect: str = "mysql",
) -> str:
    """校验 SQL，只允许单条只读查询通过。"""

    if not isinstance(sql, str) or not sql.strip():
        raise SQLGuardError("SQL 不能为空")

    try:
        # 将 SQL 解析为 AST，便于检查真实语法结构
        statements = [
            statement
            for statement in sqlglot.parse(sql, read=dialect)
            if statement is not None
        ]
    except ParseError as exc:
        raise SQLGuardError(f"SQL 解析失败：{exc}") from exc

    # 不允许一次执行多条 SQL
    if len(statements) != 1:
        raise SQLGuardError("只允许执行一条 SQL 语句")

    tree = statements[0]

    # 顶层语句必须是查询
    if not isinstance(tree, ALLOWED_QUERY_TYPES):
        raise SQLGuardError("禁止执行非查询语句")

    # 同时检查查询内部节点，拦截潜藏的危险操作
    for node in tree.walk():
        if type(node).__name__ in BLOCKED_NODE_NAMES:
            raise SQLGuardError(
                f"检测到禁止的 SQL 节点：{type(node).__name__}"
            )

    # 返回标准化后的 SQL
    return tree.sql(dialect=dialect)