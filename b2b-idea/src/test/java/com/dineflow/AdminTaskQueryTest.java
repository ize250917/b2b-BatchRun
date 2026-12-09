package com.dineflow;

import com.dineflow.customer.entity.Customer;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminTaskQueryTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OrderMapper orderMapper;
    @Autowired CustomerMapper customerMapper;

    private String adminToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "admin", "123456", "ADMIN");
    }

    private JsonNode data(String token, String url, String... params) throws Exception {
        var request = get(url).header("Authorization", "Bearer " + token);
        for (int i = 0; i + 1 < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        String response = mvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    private Order anyOrder() {
        return orderMapper.selectList(null).get(0);
    }

    @Test
    void adminCanListTasks() throws Exception {
        String token = adminToken();

        mvc.perform(get("/api/admin/tasks")
                        .header("Authorization", "Bearer " + token)
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").isNumber())
                .andExpect(jsonPath("$.data.records").isArray());
    }

    @Test
    void filtersByOrderNo() throws Exception {
        String token = adminToken();
        Order order = anyOrder();
        String part = order.getOrderNo().substring(0, Math.min(8, order.getOrderNo().length()));

        JsonNode data = data(token, "/api/admin/tasks", "orderNo", part, "page", "1", "size", "10");

        assertThat(data.path("records").size()).isGreaterThan(0);
        assertThat(data.path("records").get(0).path("orderNo").asText()).contains(part);
    }

    @Test
    void filtersByStatus() throws Exception {
        String token = adminToken();

        JsonNode data = data(token, "/api/admin/tasks", "status", "DELIVERING", "page", "1", "size", "50");

        assertThat(data.path("records").size()).isGreaterThan(0);
        data.path("records").forEach(row ->
                assertThat(row.path("status").asText()).isEqualTo("DELIVERING"));
    }

    @Test
    void filtersByCustomerName() throws Exception {
        String token = adminToken();
        Order order = anyOrder();
        Customer customer = customerMapper.selectById(order.getCustomerId());

        JsonNode data = data(token, "/api/admin/tasks",
                "customerName", customer.getName(), "page", "1", "size", "50");

        assertThat(data.path("records").size()).isGreaterThan(0);
        data.path("records").forEach(row ->
                assertThat(row.path("customerName").asText()).contains(customer.getName()));
    }

    @Test
    void filtersByCreatedDateRange() throws Exception {
        String token = adminToken();
        Order order = anyOrder();
        LocalDate date = order.getCreatedAt().toLocalDate();

        JsonNode data = data(token, "/api/admin/tasks",
                "startDate", date.toString(), "endDate", date.toString(),
                "page", "1", "size", "50");

        assertThat(data.path("records").size()).isGreaterThan(0);
    }

    @Test
    void adminCanSeeTaskDetail() throws Exception {
        String token = adminToken();
        Order order = anyOrder();

        mvc.perform(get("/api/admin/tasks/" + order.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.orderNo").value(order.getOrderNo()))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.statusLogs").isArray());
    }

    @Test
    void customerCannotAccessAdminTasks() throws Exception {
        String token = TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");

        mvc.perform(get("/api/admin/tasks")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
