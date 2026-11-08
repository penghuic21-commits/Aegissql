from app.agents.state import AgentState
from app.services.java_sandbox_client import java_sandbox_client


async def execute_sql(state: AgentState) -> dict:
    """调用 Java 安全沙盒执行经过校验的 SQL。"""

    try:
        rows = await java_sandbox_client.execute_sql(
            trace_id=state["trace_id"],
            datasource_id=state["datasource_id"],
            tenant_id=state["tenant_id"],
            tenant_code=state["tenant_code"],
            secured_sql=state["secured_sql"],
        )

        return {
            "query_results": rows,
            "error_message": "",
            "final_status": "SUCCESS",
        }

    except Exception as e:
        return {
            "query_results": [],
            "error_message": str(e),
            "final_status": "EXECUTION_FAILED",
        }