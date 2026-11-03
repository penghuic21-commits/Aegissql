from langgraph.graph import StateGraph, START, END

from app.agents.state import AgentState
from app.agents.sql_generator import generate_sql
from app.agents.sql_validator import validate_sql


def build_agent():
    """构建 SQL 智能体工作流。"""

    graph = StateGraph(AgentState)

    # 注册节点
    graph.add_node("generate_sql", generate_sql)
    graph.add_node("validate_sql", validate_sql)

    # 设置执行顺序
    graph.add_edge(START, "generate_sql")
    graph.add_edge("generate_sql", "validate_sql")
    graph.add_edge("validate_sql", END)

    return graph.compile()


# 创建全局 Agent 实例
agent = build_agent()