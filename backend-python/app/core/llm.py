from langchain_openai import ChatOpenAI

from app.core.config import settings


llm = ChatOpenAI(
    model=settings.dashscope_model,
    api_key=settings.dashscope_api_key,
    base_url=settings.dashscope_base_url,
    temperature=0,
)