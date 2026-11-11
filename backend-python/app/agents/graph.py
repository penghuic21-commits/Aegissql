from langgraph.graph import StateGraph, START, END

from app.agents.state import AgentState
from app.agents.sql_generator import generate_sql
from app.agents.sql_validator import validate_sql
from app.agents.execute_sql import execute_sql


def route_after_validation(state: AgentState) -> str:
    """根据 SQL 校验结果决定是否执行。"""
    if state["final_status"] == "VALIDATED":
        return "execute_sql"

    return END

def check_result_quality(state: AgentState) -> dict:
    """检查 SQL 查询结果的基本质量。"""

    query_results = state.get("query_results", [])
    row_count = len(query_results)

    warnings = []

    if row_count == 0:
        warnings.append("查询结果为空，请检查查询条件或数据范围。")

    if row_count >= 500:
        warnings.append(
            "查询结果达到 500 行上限，可能存在结果截断。"
        )

    return {
        "result_row_count": row_count,
        "result_warnings": warnings,
    }

def route_after_execution(state: AgentState) -> str:
    """根据 SQL 执行结果和异常类型决定是否重试。"""

    if state["final_status"] == "SUCCESS":
        return "check_result_quality"

    retry_count = state.get("retry_count", 0)
    max_retries = state.get("max_retries", 0)

    if (
        state["final_status"] == "EXECUTION_FAILED"
        and state.get("retryable", False)
        and retry_count < max_retries
    ):
        return "prepare_retry"

    return END

def prepare_retry(state: AgentState) -> dict:
    """记录一次实际发生的重试。"""
    return {
        "retry_count": state.get("retry_count", 0) + 1
    }


def build_agent():
    graph = StateGraph(AgentState)

    graph.add_node("generate_sql", generate_sql)
    graph.add_node("validate_sql", validate_sql)
    graph.add_node("execute_sql", execute_sql)
    graph.add_node("prepare_retry", prepare_retry)
    graph.add_node("check_result_quality", check_result_quality)

    graph.add_edge(START, "generate_sql")
    graph.add_edge("generate_sql", "validate_sql")

    graph.add_conditional_edges(
        "validate_sql",
        route_after_validation,
        {
            "execute_sql": "execute_sql",
            END: END,
        },
    )

    graph.add_conditional_edges(
        "execute_sql",
        route_after_execution,
        {
            "prepare_retry": "prepare_retry",
            "check_result_quality": "check_result_quality",
            END: END,
        },
    )

    graph.add_edge("prepare_retry", "generate_sql")

    graph.add_edge("check_result_quality", END)

    return graph.compile()


agent = build_agent()