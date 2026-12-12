import json
import hmac

from fastapi import Depends, Header, HTTPException
from app.core.config import settings
from fastapi import APIRouter
from fastapi.responses import StreamingResponse

from app.agents.graph import agent
from app.agents.state import AgentState
from app.schemas.agent import AgentRequest

router = APIRouter(prefix="/api/agent", tags=["智能体"])


def verify_internal_token(
    x_internal_token: str = Header(default=""),
):
    expected_token = settings.internal_api_token

    if not expected_token or not hmac.compare_digest(
        x_internal_token,
        expected_token,
    ):
        raise HTTPException(
            status_code=401,
            detail="无效的内部服务认证凭证",
        )

@router.post("/analyze", dependencies=[Depends(verify_internal_token)])
async def analyze(request: AgentRequest):
    """调用 LangGraph 智能体并通过 SSE 返回结果。"""

    async def event_stream():
        initial_state: AgentState = {
            "session_id": request.session_id,
            "tenant_code": request.tenant_code,
            "datasource_id": request.datasource_id,
            "question": request.question,
            "selected_tables": [],
            "generated_sql": "",
            "secured_sql": "",
            "retry_count": 0,
            "max_retries": request.max_retries,
            "error_message": "",
            "error_code": "",
            "retryable": False,
            "final_status": "",
            "tenant_id": request.tenant_id,
            "table_access_types": request.table_access_types,
            "table_schemas": [
                schema.model_dump()
                for schema in request.table_schemas
            ],
            "trace_id": request.trace_id,
            "query_results": [],
            "result_row_count": 0,
            "result_warnings": [],
            "result_explanation": "",
        }

        try:
            result = await agent.ainvoke(initial_state)

            payload = {
                "status": result["final_status"],
                "sessionId": request.session_id,
                "traceId": request.trace_id,
                "generatedSql": result["generated_sql"],
                "securedSql": result["secured_sql"],
                "selectedTables": result.get("selected_tables", []),
                "retryCount": result.get("retry_count", 0),
                "errorCode": result.get("error_code", ""),
                "queryResults": result["query_results"],
                "resultRowCount": result.get("result_row_count", 0),
                "resultWarnings": result.get("result_warnings", []),
                "resultExplanation": result.get("result_explanation", ""),
                "errorMessage": result["error_message"],
            }

            yield (
                "event: result\n"
                f"data: {json.dumps(payload, ensure_ascii=False)}\n\n"
            )

        except Exception as e:
            payload = {
                "status": "FAILED",
                "sessionId": request.session_id,
                "traceId": request.trace_id,
                "message": str(e),
            }

            yield (
                "event: error\n"
                f"data: {json.dumps(payload, ensure_ascii=False)}\n\n"
            )

    return StreamingResponse(
        event_stream(),
        media_type="text/event-stream",
    )