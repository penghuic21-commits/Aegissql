import sqlglot
from sqlglot import exp

from app.agents.state import AgentState
from app.core.sql_guard import SQLGuardError
from app.core.tenant_guard import inject_tenant_filter


def validate_sql(state: AgentState) -> dict:
    """调用租户 SQL 安全校验器。"""

    sql = state.get("generated_sql", "").strip()

    try:
        secured_sql = inject_tenant_filter(
            sql=sql,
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