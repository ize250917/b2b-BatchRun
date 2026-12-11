# =====================================================================
# 文件：main.py
# 模块：b2b-agent（智能客服 Python 服务）
# 作用：给 Spring Boot 提供 POST /chat，内部完成：
#       1) 接收 Java 转发过来的商户 JWT
#       2) LangChain 调大模型
#       3) 模型决定是否调用 query_order / reassign_order
#       4) 工具带着 JWT 回调 Java 的订单接口
#       5) 把最终回复返回给 Java
#
# 重要说明：
#   这里没有使用 langchain.agents.AgentExecutor。
#   原因：Python 3.14 + langchain 0.3.x 的旧 Chain/Pydantic 组合在 import 时会报
#   "TypeError: 'function' object is not subscriptable"。
#   手动工具循环只依赖 langchain-core + langchain-openai，行为等价，也更容易理解。
# =====================================================================

import os
import requests
from fastapi import FastAPI, Header
from pydantic import BaseModel
from dotenv import load_dotenv

from langchain_core.messages import HumanMessage, SystemMessage, ToolMessage
from langchain_core.tools import tool
from langchain_openai import ChatOpenAI

# 读取 .env：LLM_API_KEY / LLM_MODEL / LLM_BASE_URL / JAVA_BASE
# 配置环境
load_dotenv()

app = FastAPI()
JAVA_BASE = os.getenv("JAVA_BASE", "http://localhost:8080")

# 大模型客户端。DeepSeek/通义等 OpenAI 兼容接口都可以这样接。
# 模型必须支持 tool calling，否则不会主动调用 query_order / reassign_order。
llm = ChatOpenAI(
    model=os.getenv("LLM_MODEL", "deepseek-chat"),
    base_url=os.getenv("LLM_BASE_URL"),
    api_key=os.getenv("LLM_API_KEY"),
    temperature=0,
)

SYSTEM_PROMPT = """
你是“批运”的商户客服，服务对象是同城配送的商户。

规则：
1. 用户问订单状态时，必须调用 query_order，不要编造订单信息。
2. 用户说送不了、改地址、改时间、改派时，调用 reassign_order。
3. 用户提到退款、投诉、赔偿、人工，直接说“已为您转人工客服”，不要调用工具。
4. 查不到订单就如实说查不到，不要猜。
"""


class ChatRequest(BaseModel):
    """Java 网关发过来的请求体。"""
    sessionId: str | None = None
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


@app.post("/chat")
def chat(req: ChatRequest, authorization: str = Header(...)):
    """
    Java 网关调用入口。

    Java 会转发 Authorization 头，例如：
    Authorization: Bearer eyJ...
    """

    # 1. 简单兜底：退款/投诉/赔偿/人工不交给模型，直接转人工
    if any(word in req.message for word in ["退款", "投诉", "赔偿", "人工"]):
        return {
            "reply": "已为您转人工客服，请稍候。",
            "handoff": True,
            "toolCalls": [],
        }

    # 2. 创建工具，并把工具 schema 绑定给模型
    tools = build_tools(authorization)
    tools_by_name = {item.name: item for item in tools}
    llm_with_tools = llm.bind_tools(tools)

    # 3. 维护对话消息：
    #    system 规则 + 用户消息 + 模型回复（可能带 tool_calls）+ 工具结果
    messages = [
        SystemMessage(content=SYSTEM_PROMPT),
        HumanMessage(content=req.message),
    ]
    tool_calls_log = []

    # 4. 手动 Agent 循环：模型要工具就执行，最多 5 轮
    for _ in range(5):
        response = llm_with_tools.invoke(messages)
        messages.append(response)

        # 模型没有要求调用工具，说明可以直接回复用户
        if not response.tool_calls:
            return {
                "reply": str(response.content or ""),
                "handoff": False,
                "toolCalls": tool_calls_log,
            }

        # 模型要求调用一个或多个工具
        for call in response.tool_calls:
            name = call["name"]
            args = call["args"]
            tool_item = tools_by_name.get(name)

            if tool_item is None:
                result = f"未知工具：{name}"
            else:
                try:
                    result = tool_item.invoke(args)
                except Exception as exc:
                    result = f"工具调用失败：{exc}"

            tool_calls_log.append({"name": name, "input": args})

            # 把工具结果写回对话，模型下一轮才能继续推理
            messages.append(
                ToolMessage(content=str(result), tool_call_id=call["id"])
            )

    # 5. 超过最大轮数，转人工兜底
    return {
        "reply": "这个问题有点复杂，已为您转人工客服。",
        "handoff": True,
        "toolCalls": tool_calls_log,
    }


# 允许在 PyCharm 里直接右键运行 main.py 启动服务。
# 等价于命令行：uvicorn main:app --host 0.0.0.0 --port 8000
if __name__ == "__main__":
    import uvicorn
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=False)
