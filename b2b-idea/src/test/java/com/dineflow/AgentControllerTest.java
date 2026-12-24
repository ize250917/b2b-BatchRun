package com.dineflow;

import com.dineflow.agent.AgentClient;
import com.dineflow.agent.dto.AgentChatRequest;
import com.dineflow.agent.dto.AgentChatResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 文件：AgentControllerTest.java
 * 模块：agent（智能客服网关测试）
 * 作用：不启动 Python 的情况下，验证 Java 网关的契约和权限。
 *
 * <p>这里用 {@code @MockitoBean} 把 AgentClient 替换成 Mock：
 * 测试只关心「Controller 有没有正确接参数、返回结构对不对、权限对不对」，
 * 不关心 Python/大模型是否真的跑起来。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AgentControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @MockitoBean AgentClient agentClient;

    @Test
    void customerCanCallAgent() throws Exception {
        when(agentClient.chat(any(AgentChatRequest.class), eq(1L), anyString()))
                .thenReturn(new AgentChatResponse("你好，我是批运客服", false, List.of()));

        String token = TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");

        mvc.perform(post("/api/agent/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"s-1\",\"message\":\"订单到哪了\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.reply").value("你好，我是批运客服"))
                .andExpect(jsonPath("$.data.handoff").value(false));
    }

    @Test
    void adminCannotCallAgent() throws Exception {
        String token = TestAuthSupport.login(mvc, json, "admin", "123456", "ADMIN");

        mvc.perform(post("/api/agent/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hi\"}"))
                .andExpect(status().isForbidden());
    }
}
