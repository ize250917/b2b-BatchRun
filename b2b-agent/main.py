# =====================================================================
# 文件：main.py
# 模块：b2b-agent（智能客服 Python 服务）
# 作用：给 Spring Boot 提供 POST /chat，内部完成：
#       1) 接收 Java 转发过来的商户 JWT
#       2) LangGraph Agent 调大模型
#       3) 模型决定是否调用 query_order / reassign_order
#       4) 工具带着 JWT 回调 Java 的订单接口
#       5) 把最终回复返回给 Java
#
# 重要说明：
#   这里用 LangChain 1.x 的 create_agent 组装 Agent（底层是 LangGraph 图）。
#   短期记忆（checkpointer + thread_id）后续在 chat() 调用处接入。
# =====================================================================

import hmac
import os
import requests
from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel
from dotenv import load_dotenv

from langchain.agents import create_agent
from langchain_core.messages import HumanMessage
from langchain_core.tools import tool
from langchain_openai import ChatOpenAI
from langgraph.errors import GraphRecursionError
from langgraph.checkpoint.memory import InMemorySaver

# 读取 .env：LLM_API_KEY / LLM_MODEL / LLM_BASE_URL / JAVA_BASE / AGENT_SECRET
# 配置环境
load_dotenv()

app = FastAPI()
JAVA_BASE = os.getenv("JAVA_BASE", "http://localhost:8080")

# Java → Python 内部鉴权共享密钥：必须与 Java 侧环境变量 AGENT_SECRET 一致。
# 没有配置时直接启动失败，避免服务在无鉴权状态下运行。
AGENT_SECRET = os.getenv("AGENT_SECRET", "")
if not AGENT_SECRET:
    raise RuntimeError("AGENT_SECRET 未配置，请在 b2b-agent/.env 和环境变量中设置")

# 大模型客户端。DeepSeek/通义等 OpenAI 兼容接口都可以这样接。
# 模型必须支持 tool calling，否则不会主动调用 query_order / reassign_order。
llm = ChatOpenAI(
    model=os.getenv("LLM_MODEL", "deepseek-chat"),
    base_url=os.getenv("LLM_BASE_URL"),
    api_key=os.getenv("LLM_API_KEY"),
    temperature=0,
)

checkpointer = InMemorySaver()

SYSTEM_PROMPT = """
你是“批运”的商户客服，服务对象是同城配送的商户。

规则：
1. 用户问订单状态时，必须调用 query_order，不要编造订单信息。
2. 用户说送不了、改地址、改时间、改派时，调用 reassign_order。
3. 用户提到退款、投诉、赔偿、人工，直接说“已为您转人工客服”，不要调用工具。
4. 查不到订单就如实说查不到，不要猜。
"""

#多轮对话（短期记忆）
class ChatRequest(BaseModel):
    """Java 网关发过来的请求体。"""
    sessionId: str | None = None
    userId: int | None = None
    message: str


def build_tools(authorization: str):
    """
    每次请求都创建一组工具，把当前商户的 JWT 捕获进去。

    为什么不在模块启动时创建一次：
    - JWT 是每个用户不同的，不能做成全局变量；
    - 工具内部调 Java 时必须带当前用户的 Authorization，
      这样订单归属校验仍然由 Spring Security 负责。
    """

    @tool
    def query_order(order_no: str) -> str:
        """根据订单号查询订单状态、车辆、批次和预约时间。"""
        response = requests.get(
            f"{JAVA_BASE}/api/mobile/orders/by-no/{order_no}",
            headers={"Authorization": authorization},
            timeout=10,
        )
        return response.text

    @tool
    def reassign_order(order_no: str, reason: str) -> str:
        """用户反馈无法配送时，把订单改派回待分配。"""
        response = requests.post(
            f"{JAVA_BASE}/api/mobile/orders/by-no/{order_no}/reassign",
            headers={"Authorization": authorization},
            json={"reason": reason},
            timeout=10,
        )
        return response.text

    return [query_order, reassign_order]

# LangGraph Agent 入口
@app.post("/chat")
def chat(
    req: ChatRequest,
    authorization: str = Header(...),
    x_agent_secret: str | None = Header(default=None),
):
    """
    Java 网关调用入口。

    Java 会转发 Authorization 头，例如：
    Authorization: Bearer eyJ...
    并通过 X-Agent-Secret 头带上内部共享密钥，防止 8000 端口被直接调用。
    """

    # 0. 校验 Java → Python 内部共享密钥，不匹配直接拒绝
    if not x_agent_secret or not hmac.compare_digest(x_agent_secret, AGENT_SECRET):
        raise HTTPException(status_code=401, detail="未授权的内部调用")

    # 1. 简单兜底：退款/投诉/赔偿/人工不交给模型，直接转人工
    if any(word in req.message for word in ["退款", "投诉", "赔偿", "人工"]):
        return {
            "reply": "已为您转人工客服，请稍候。",
            "handoff": True,
            "toolCalls": [],
        }

    # 2. 每次请求创建工具（捕获当前商户 JWT），再用 create_agent 组装 Agent。
    #    system 规则由 system_prompt 注入。
    tools = build_tools(authorization)
    agent = create_agent(llm, tools, system_prompt=SYSTEM_PROMPT,
                         checkpointer = checkpointer,
                        )

    # 3. 调用 Agent。
    #    短期记忆后续在这里接入：create_agent 传入 checkpointer，
    #    invoke 的 config 里加 {"configurable": {"thread_id": ...}}。
    #    recursion_limit 控制工具循环轮数，约等于原来的最多 5 轮。
    thread_id = f"{req.userId}:{req.sessionId or 'default'}"
    try:
        result = agent.invoke(
            {"messages": [HumanMessage(content=req.message)]},
            config={"recursion_limit": 12,"configurable": {"thread_id": thread_id}},
        )
    except GraphRecursionError:
        return {
            "reply": "这个问题有点复杂，已为您转人工客服。",
            "handoff": True,
            "toolCalls": [],
        }

    messages = result["messages"]

    # 4. 从消息记录里提取本轮工具调用（AIMessage.tool_calls），
    #    保持与小程序约定的返回结构不变。
    last_human = max(i for i, item in enumerate(messages) if isinstance(item, HumanMessage))

    tool_calls_log = []
    for item in messages[last_human + 1:]:
        for call in getattr(item, "tool_calls", None) or []:
            tool_calls_log.append({"name": call["name"], "input": call["args"]})

    # 5. 最后一条消息即模型给用户的最终回复
    last = messages[-1]
    return {
        "reply": str(last.content or ""),
        "handoff": False,
        "toolCalls": tool_calls_log,
    }


# 允许在 PyCharm 里直接右键运行 main.py 启动服务。
# 等价于命令行：uvicorn main:app --host 0.0.0.0 --port 8000
if __name__ == "__main__":
    import uvicorn
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=False)
