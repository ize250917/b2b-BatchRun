package com.dineflow.agent.dto;

import java.util.List;
import java.util.Map;

/**
 * 文件：AgentChatResponse.java
 * 模块：agent（智能客服网关）
 * 作用：Java 网关把 Python 的返回原样交给小程序。
 *
 * <p>字段含义：</p>
 * <ul>
 *   <li>reply：客服最终回复给用户看的文本。</li>
 *   <li>handoff：是否转人工。true 时小程序显示「已转人工」。</li>
 *   <li>toolCalls：本次 Agent 调用了哪些工具（query_order / reassign_order），
 *       方便前端展示「已查询订单」或调试。第一版可以为空数组。</li>
 * </ul>
 *
 * <p>这里用 {@code List<Map<String, Object>>} 而不是专用类，是因为工具调用的结构
 * 由 Python 侧决定，Java 只是透传，不需要理解每个字段。</p>
 *
 * @param reply    客服回复
 * @param handoff  是否转人工
 * @param toolCalls 工具调用记录
 */
public record AgentChatResponse(
        String reply,
        Boolean handoff,
        List<Map<String, Object>> toolCalls) {
}
