from app.agents.state import AgentState
from app.services.java_sandbox_client import java_sandbox_client, JavaSandboxError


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
            "error_code": "",
            "retryable": False,
            "final_status": "SUCCESS",
        }

    except JavaSandboxError as e:
        return {
            "query_results": [],
            "error_message": str(e),
            "error_code": e.error_code,
            "retryable": e.retryable,
            "final_status": "EXECUTION_FAILED",
        }

    except Exception as e:
        return {
            "query_results": [],
            "error_message": str(e),
            "error_code": "UNEXPECTED_EXECUTION_ERROR",
            "retryable": False,
            "final_status": "EXECUTION_FAILED",
        }