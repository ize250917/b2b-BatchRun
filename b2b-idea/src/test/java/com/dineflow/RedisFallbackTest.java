package com.dineflow;

import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.ServerSocket;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Redis 不可用时，缓存读写异常被吞掉并降级查库，接口仍正常返回。
 */
@SpringBootTest(properties = {
        "app.cache.enabled=true",
        "spring.data.redis.timeout=300ms",
        "spring.data.redis.connect-timeout=300ms"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RedisFallbackTest {

    private static final int DEAD_REDIS_PORT;

    static {
        try (ServerSocket socket = new ServerSocket(0)) {
            DEAD_REDIS_PORT = socket.getLocalPort();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.port", () -> DEAD_REDIS_PORT);
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OrderMapper orderMapper;

    private String adminToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "admin", "123456", "ADMIN");
    }

    @Test
    void orderDetailFallsBackToDatabaseWhenRedisUnavailable() throws Exception {
        String token = adminToken();
        Order order = orderMapper.selectList(null).get(0);

        mvc.perform(get("/api/admin/tasks/" + order.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.orderNo").value(order.getOrderNo()));
    }

    @Test
    void reviewSummaryFallsBackToDatabaseWhenRedisUnavailable() throws Exception {
        String token = adminToken();

        mvc.perform(get("/api/admin/reviews/summary")
                        .param("vehicleId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").isNumber());
    }
}
