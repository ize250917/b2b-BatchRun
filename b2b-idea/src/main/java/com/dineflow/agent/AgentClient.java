package com.dineflow.agent;

import com.dineflow.agent.dto.AgentChatRequest;
import com.dineflow.agent.dto.AgentChatResponse;
import com.dineflow.common.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 文件：AgentClient.java
 * 模块：agent（智能客服网关）
 * 作用：Java 调用 Python 智能客服服务的 HTTP 客户端。
 *
 * <p>完整链路：</p>
 * <pre>
 * 小程序
 *   → AgentController（8080）
 *   → AgentClient（本类）
 *   → Python FastAPI /chat（8000）
 *   → LangChain / 大模型 / 工具
 * </pre>
 *
 * <p>两个关键点：</p>
 * <ol>
 *   <li><b>必须转发 Authorization 头</b>。Python 的工具会拿这个 JWT 回调
 *       Spring Boot 的 /api/mobile/orders/**，订单归属校验仍由 Spring Security 负责。</li>
 *   <li><b>Python 不可用要转成 503</b>。连接拒绝、超时、Python 5xx 都捕获，
 *       返回「客服暂时不可用」，不要让小程序看到 500 或堆栈。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentClient {

    private final RestClient agentRestClient;

    /**
     * 调用 Python 的 /chat。
     *
     * @param request       聊天请求（sessionId + message）
     * @param userId        当前登录商户 ID（来自 JWT，由 Controller 传入）
     * @param authorization 小程序的 Authorization 头，原样转发
     * @return Python 返回的 reply / handoff / toolCalls
     */
    public AgentChatResponse chat(AgentChatRequest request, Long userId, String authorization) {
        try {
            return agentRestClient.post()
                    .uri("/chat")
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    // 把 userId 一起发给 Python，用于生成 thread_id 区分不同商户的会话
                    .body(new ForwardRequest(request.sessionId(), userId, request.message()))
                    .retrieve()
                    .body(AgentChatResponse.class);  //把返回的响应体自动反序列化成 AgentChatResponse 对象
        } catch (HttpClientErrorException e) {
            // 例如 X-Agent-Secret 不一致被 Python 拒绝（401）：多半是两边 AGENT_SECRET 没配对
            log.warn("Agent 服务鉴权失败或请求被拒绝，请检查 AGENT_SECRET 配置: {}", e.getMessage());
            throw new BizException(HttpStatus.SERVICE_UNAVAILABLE, "客服暂时不可用");
        } catch (RestClientException e) {
            // 连接拒绝、超时、Python 5xx 都会进入这里
            log.warn("Agent 服务调用失败: {}", e.getMessage());
            throw new BizException(HttpStatus.SERVICE_UNAVAILABLE, "客服暂时不可用");
        }
    }

    /** 发给 Python /chat 的请求体，字段与 Python ChatRequest 对应 */
    private record ForwardRequest(String sessionId, Long userId, String message) {
    }
}
