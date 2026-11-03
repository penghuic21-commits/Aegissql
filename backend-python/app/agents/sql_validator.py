from app.agents.state import AgentState
from app.core.sql_guard import validate_readonly_query, SQLGuardError


def validate_sql(state: AgentState) -> dict:
    """调用统一 SQL Guard 校验生成的 SQL。"""

    sql = state.get("generated_sql", "").strip()

    try:
        secured_sql = validate_readonly_query(sql)

        return {
            "secured_sql": secured_sql,
            "error_message": "",
            "final_status": "VALIDATED",
        }

    except SQLGuardError as e:
        return {
            "secured_sql": "",
            "error_message": str(e),
            "final_status": "REJECTED",
        }