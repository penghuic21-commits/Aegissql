import json

from fastapi import APIRouter
from starlette.responses import StreamingResponse

from app.schemas.agent import AgentRequest

router=APIRouter(prefix="/api/agent",tags=["智能体"])

@router.post("/analyze")
async def analyze(request:AgentRequest):
    """接受java网关的查询请求，暂时返回SSE占位事件"""

    async def event_stream():
        payload={
            "status":"accepted",
            "sessionId":request.session_id,
            "message":"请求已接受，智能体流程尚未接入"
        }

        yield (
            f"event:status\n"
            f"data:{json.dumps(payload,ensure_ascii=False)}\n\n"
        )

    return StreamingResponse(
        event_stream(),
        media_type="text/event-stream"
    )

