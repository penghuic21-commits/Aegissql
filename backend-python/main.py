import uvicorn
from fastapi import FastAPI

from app.core.config import settings
from app.api.agent import router as agent_router

app = FastAPI(
    title=settings.app_name,
    description="企业级安全 AI 数据分析平台",
    version="0.1.0",
)
app.include_router(agent_router)


@app.get("/health")
async def health_check():
    """检查 Python 服务是否正常运行。"""
    return {
        "status": "ok",
        "service": "aegissql-python",
    }


if __name__ == "__main__":
    # 使用 .env 中配置的地址和端口启动服务
    uvicorn.run(
        "main:app",
        host=settings.app_host,
        port=settings.app_port,
        reload=True,
    )