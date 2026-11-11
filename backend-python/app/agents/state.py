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
    max_retries: int
    error_message: str
    error_code: str
    retryable: bool
    final_status: str

    tenant_id: str
    table_access_types: dict[str, str]

    table_schemas: list[dict[str, str | None]]

    # SQL 执行相关
    trace_id: str
    query_results: list[dict]

    # 查询结果质量检查
    result_row_count: int
    result_warnings: list[str]

    # 查询结果解释
    result_explanation: str