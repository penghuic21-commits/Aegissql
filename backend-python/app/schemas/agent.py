from typing import Literal

from pydantic import BaseModel, Field


class TableSchemaInfo(BaseModel):
    """数据表结构信息"""

    table_name: str = Field(alias="tableName")
    table_description: str | None = Field(
        default=None, alias="tableDescription"
    )
    schema_description: str | None = Field(
        default=None, alias="schemaDescription"
    )
    foreign_key_tables: str | None = Field(
        default=None, alias="foreignKeyTables"
    )
    dictionary_columns: str | None = Field(
        default=None, alias="dictionaryColumns"
    )

class AgentRequest(BaseModel):
    """java网关传递给python智能体的请求参数"""

    session_id: str = Field(alias="sessionId", min_length=1, max_length=128)
    trace_id: str = Field(alias="traceId", min_length=1)
    tenant_code: str = Field(alias="tenantCode")
    datasource_id: int = Field(alias="datasourceId", gt=0)
    question: str = Field(min_length=1, max_length=2000)
    max_retries: int = Field(default=3, alias="maxRetries", ge=0, le=3)
    tenant_id: str = Field(alias="tenantId", min_length=1)
    table_access_types: dict[str, Literal["TENANT", "GLOBAL"]] = Field(
        alias="tableAccessTypes"
    )
    table_schemas: list[TableSchemaInfo] = Field(
        default_factory=list,
        alias="tableSchemas"
    )
