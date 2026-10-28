import sqlglot
from sqlglot import exp
from sqlglot.errors import ParseError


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

    # 检查整棵 AST，拦截危险操作
    for node in tree.walk():
        if type(node).__name__ in BLOCKED_NODE_NAMES:
            raise SQLGuardError(
                f"检测到禁止的 SQL 节点：{type(node).__name__}"
            )

    # 通过安全校验后，再修改顶层查询的 LIMIT
    _apply_max_result_limit(tree)

    return tree.sql(dialect=dialect)