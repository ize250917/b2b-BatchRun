package com.dineflow.agent.dto;

/**
 * 文件：AgentChatRequest.java
 * 模块：agent（智能客服网关）
 * 作用：小程序发给 Java 网关的聊天请求体。
 *
 * <p>为什么只有两个字段：</p>
 * <ul>
 *   <li>sessionId：会话 ID，后面做多轮对话时用来找历史；第一版 Python 可以先不用。</li>
 *   <li>message：用户输入的自然语言，例如「DF... 到哪了？」。</li>
 * </ul>
 *
 * <p>注意：这里<b>不要</b>放 customerId。当前用户是谁由 JWT 决定，
 * 如果让前端传 customerId，用户就能伪造别人的身份。</p>
 *
 * @param sessionId 会话 ID，可空
 * @param message   用户消息，必填
 */
public record AgentChatRequest(String sessionId, String message) {
}
