from app.agents.state import AgentState
from app.core.llm import llm


SQL_GENERATION_PROMPT = """
你是 AegisSQL 的 SQL 专家。

根据用户的问题生成 SQL 查询语句。

要求：
1. 只允许生成 SELECT 查询。
2. 不允许生成 INSERT、UPDATE、DELETE、DROP 等修改数据的语句。
3. 只输出 SQL，不要输出 Markdown 代码块或解释。
4. 如果缺少必要的表结构信息，不要猜测表名和字段名。

用户问题：
{question}

可用数据表：
{selected_tables}
"""


def generate_sql(state: AgentState) -> dict:
    """根据用户问题生成 SQL。"""

    prompt = SQL_GENERATION_PROMPT.format(
        question=state["question"],
        selected_tables=state.get("selected_tables", []),
    )

    response = llm.invoke(prompt)

    return {
        "generated_sql": response.content.strip()
    }