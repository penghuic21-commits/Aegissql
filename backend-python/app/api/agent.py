import json

from fastapi import APIRouter
from fastapi.responses import StreamingResponse

from app.agents.graph import agent
from app.agents.state import AgentState
from app.schemas.agent import AgentRequest

router = APIRouter(prefix="/api/agent", tags=["智能体"])


@router.post("/analyze")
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
            "error_message": "",
            "final_status": "",
        }

        try:
            result = await agent.ainvoke(initial_state)

            payload = {
                "status": result["final_status"],
                "sessionId": request.session_id,
                "generatedSql": result["generated_sql"],
                "securedSql": result["secured_sql"],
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