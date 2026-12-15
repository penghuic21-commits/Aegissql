import sqlglot
from sqlglot import exp

from app.agents.state import AgentState
from app.core.sql_guard import (
    SQLGuardError,
    validate_readonly_query,
)
from app.core.tenant_guard import inject_tenant_filter


def validate_sql(state: AgentState) -> dict:
    """调用只读 SQL 校验器和租户 SQL 安全校验器。"""

    sql = state.get("generated_sql", "").strip()

    # 识别模型主动触发的边界拒答协议，直接透传清晰的中文拒答说明
    if sql.upper().startswith("CANNOT_ANSWER:") or sql.upper().startswith("CANNOT_ANSWER："):
        sep = ":" if ":" in sql else "："
        reason = sql.split(sep, 1)[1].strip()
        return {
            "secured_sql": "",
            "selected_tables": [],
            "error_message": reason or "当前请求超出只读数据查询范围或所需表/字段不存在，已拒绝执行。",
            "final_status": "REJECTED",
        }

    try:
        # 第一步：验证 SQL 是否只读，并限制最大返回行数
        validated_sql = validate_readonly_query(
            sql,
            dialect="mysql",
        )

        # 第二步：注入租户隔离条件
        secured_sql = inject_tenant_filter(
            sql=validated_sql,
            tenant_id=state.get("tenant_id", ""),
            table_access_types=state.get("table_access_types", {}),
        )

        tree = sqlglot.parse_one(secured_sql, read="mysql")

        selected_tables = list(dict.fromkeys(
            table.name for table in tree.find_all(exp.Table)
        ))

        return {
            "secured_sql": secured_sql,
            "selected_tables": selected_tables,
            "error_message": "",
            "final_status": "VALIDATED",
        }

    except SQLGuardError as e:
        return {
            "secured_sql": "",
            "error_message": str(e),
            "final_status": "REJECTED",
        }