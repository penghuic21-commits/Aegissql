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


def build_agent():
    graph = StateGraph(AgentState)

    graph.add_node("generate_sql", generate_sql)
    graph.add_node("validate_sql", validate_sql)
    graph.add_node("execute_sql", execute_sql)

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

    graph.add_edge("execute_sql", END)

    return graph.compile()


agent = build_agent()