from typing import Literal

from pydantic import BaseModel, Field


class AgentRequest(BaseModel):
    """java网关传递给python智能体的请求参数"""

    session_id: str = Field(alias="sessionId")
    tenant_code: str = Field(alias="tenantCode")
    datasource_id: int = Field(alias="datasourceId", gt=0)
    question: str = Field(min_length=1)
    max_retries: int = Field(default=3, alias="maxRetries", ge=0, le=3)
    tenant_id: str = Field(alias="tenantId", min_length=1)
    table_access_types: dict[str, Literal["TENANT", "GLOBAL"]] = Field(
        alias="tableAccessTypes"
    )
