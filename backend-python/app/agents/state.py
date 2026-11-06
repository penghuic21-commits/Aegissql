from typing import TypedDict


class AgentState(TypedDict):
    """SQL智能体工作流状态。"""

    session_id:str
    tenant_code: str
    datasource_id: int
    question: str

    selected_tables: list[str]
    generated_sql: str
    secured_sql: str

    retry_count: int
    error_message: str

    final_status: str

    tenant_id: str
    table_access_types: dict[str, str]