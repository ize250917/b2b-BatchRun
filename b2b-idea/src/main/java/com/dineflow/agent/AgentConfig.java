package com.dineflow.agent;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 文件：AgentConfig.java
 * 模块：agent（智能客服网关）
 * 作用：创建专门访问 Python 智能客服服务的 {@link RestClient}。
 *
 * <p>为什么单独建一个 RestClient：</p>
 * <ul>
 *   <li>Python 是另一个进程，不能和数据库事务混在一起；</li>
 *   <li>大模型生成可能很慢，需要单独设置 60 秒读超时；</li>
 *   <li>baseUrl 从 {@code app.agent.url} 读取，本地/服务器切换只改配置。</li>
 * </ul>
 *
 * <p>注意：这个 Bean 只给 {@link AgentClient} 用，不要拿它去调别的业务接口。</p>
 */
@Configuration
public class AgentConfig {

    /**
     * 创建访问 Python 服务的 HTTP 客户端。
     *
     * <p>默认附带 {@code X-Agent-Secret} 请求头，Python 侧会校验该共享密钥，
     * 防止 8000 端口被绕过 Java 网关直接调用。</p>
     *
     * @param url    Python 服务地址，例如 http://localhost:8000
     * @param secret 内部共享密钥，来自环境变量 AGENT_SECRET
     * @return 带超时配置和鉴权头的 RestClient
     */
    @Bean
    public RestClient agentRestClient(
            @Value("${app.agent.url:http://localhost:8000}") String url,
            @Value("${app.agent.secret}") String secret) {

        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("AGENT_SECRET 未配置，无法调用智能客服服务");
        }

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        // 连接超时：Python 没启动时 5 秒内快速失败，不要卡住用户请求
        factory.setConnectTimeout(5000);
        // 读超时：大模型生成 + 工具调用可能需要十几秒，给 60 秒
        factory.setReadTimeout(60000);

        return RestClient.builder()
                .baseUrl(url)
                .requestFactory(factory)
                .defaultHeader("X-Agent-Secret", secret)
                .build();
    }
}
