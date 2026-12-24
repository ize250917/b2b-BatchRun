package com.dineflow.agent;

import com.dineflow.agent.dto.AgentChatRequest;
import com.dineflow.agent.dto.AgentChatResponse;
import com.dineflow.common.ApiResponse;
import com.dineflow.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 文件：AgentController.java
 * 模块：agent（智能客服网关）
 * 作用：小程序智能客服的唯一 HTTP 入口。
 *
 * <p>接口：</p>
 * <pre>
 * POST /api/agent/chat
 * 请求：{ "sessionId": "s-1001", "message": "DF... 到哪了？" }
 * 返回：{ "reply": "...", "handoff": false, "toolCalls": [] }
 * </pre>
 *
 * <p>为什么 Controller 这么薄：</p>
 * <ul>
 *   <li>它只负责收参数、取 Authorization、调 AgentClient；</li>
 *   <li>不在这里调用大模型，也不在这里写订单逻辑；</li>
 *   <li>权限由 {@code @PreAuthorize} 统一控制，只有商户能进客服。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/agent")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
public class AgentController {

    private final AgentClient agentClient;

    /**
     * 商户向智能客服发消息。
     *
     * @param request       聊天请求
     * @param authorization 当前商户的 JWT，交给 Python 工具回调 Java 时使用
     * @return 统一 ApiResponse 包装的客服响应
     */
    @PostMapping("/chat")
    public ApiResponse<AgentChatResponse> chat(
            @RequestBody AgentChatRequest request,
            @RequestHeader("Authorization") String authorization) {
        // userId 从 JWT 里取，不信任前端传的值
        return ApiResponse.ok(agentClient.chat(request, CurrentUser.id(), authorization));
    }

}
