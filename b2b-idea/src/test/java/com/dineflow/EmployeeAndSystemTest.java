package com.dineflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EmployeeAndSystemTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String login(String username, String password, String type) throws Exception {
        return TestAuthSupport.login(mvc, json, username, password, type);
    }

    private String body(Map<String, String> values) throws Exception {
        return json.writeValueAsString(values);
    }

    private long createEmployee(String token, String username, String role) throws Exception {
        Map<String, String> request = new LinkedHashMap<>();
        request.put("name", "测试员工");
        request.put("username", username);
        request.put("phone", "13900000099");
        request.put("role", role);
        String response = mvc.perform(post("/api/admin/employees")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(request)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data").path("id").asLong();
    }

    private JsonNode getData(String token, String url, String... params) throws Exception {
        MockHttpServletRequestBuilder request = get(url).header("Authorization", "Bearer " + token);
        for (int i = 0; i + 1 < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        String response = mvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    // ---------------------------------------------------------------- employees

    @Test
    void owner_can_create_update_and_disable_employee() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        Map<String, String> create = new LinkedHashMap<>();
        create.put("name", "测试员工");
        create.put("username", "tester01");
        create.put("phone", "13900000099");
        create.put("role", "DRIVER");

        String created = mvc.perform(post("/api/admin/employees")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(create)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("tester01"))
                .andExpect(jsonPath("$.data.role").value("DRIVER"))
                .andExpect(jsonPath("$.data.status").value("ENABLED"))
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = json.readTree(created).path("data").path("id").asLong();

        Map<String, String> update = new LinkedHashMap<>();
        update.put("name", "测试员工改");
        update.put("username", "tester01");
        update.put("phone", "13900000098");
        update.put("role", "DISPATCHER");

        mvc.perform(put("/api/admin/employees/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("测试员工改"))
                .andExpect(jsonPath("$.data.phone").value("13900000098"))
                .andExpect(jsonPath("$.data.role").value("DISPATCHER"))
                .andExpect(jsonPath("$.data.status").value("ENABLED"));

        mvc.perform(patch("/api/admin/employees/" + id + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED"));

        mvc.perform(get("/api/admin/employees").param("status", "DISABLED")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].username").value("tester01"));
    }

    @Test
    void dispatcher_cannot_manage_employees() throws Exception {
        String token = login("dispatcher", "123456", "ADMIN");
        mvc.perform(get("/api/admin/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void customer_and_dispatcher_cannot_read_sys_configs() throws Exception {
        String customerToken = login("13800000001", "123456", "CUSTOMER");
        mvc.perform(get("/api/admin/sys-configs")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        String dispatcherToken = login("dispatcher", "123456", "ADMIN");
        mvc.perform(get("/api/admin/sys-configs")
                        .header("Authorization", "Bearer " + dispatcherToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void customer_and_dispatcher_cannot_read_audit_logs() throws Exception {
        String customerToken = login("13800000001", "123456", "CUSTOMER");
        mvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        String dispatcherToken = login("dispatcher", "123456", "ADMIN");
        mvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + dispatcherToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void new_employee_can_login_with_default_password() throws Exception {
        String ownerToken = login("admin", "123456", "ADMIN");
        createEmployee(ownerToken, "defaultpwd01", "LOADER");

        String token = login("defaultpwd01", "123456", "ADMIN");
        assertThat(token).isNotBlank();

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("LOADER"))
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));
    }

    @Test
    void owner_cannot_disable_self() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(patch("/api/admin/employees/1/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void duplicate_username_is_rejected() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(post("/api/admin/employees")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"重复账号\",\"username\":\"admin\",\"role\":\"DRIVER\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void reset_password_restores_default_password() throws Exception {
        String ownerToken = login("admin", "123456", "ADMIN");
        long id = createEmployee(ownerToken, "resetpwd01", "DRIVER");

        String employeeToken = login("resetpwd01", "123456", "ADMIN");
        mvc.perform(post("/api/auth/password")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"123456\",\"newPassword\":\"changed123\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"resetpwd01\",\"password\":\"123456\",\"type\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/admin/employees/" + id + "/reset-password")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        String token = login("resetpwd01", "123456", "ADMIN");
        assertThat(token).isNotBlank();
    }

    @Test
    void employee_list_supports_filters_and_pagination() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(get("/api/admin/employees").param("keyword", "driver")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].username").value("driver01"));

        mvc.perform(get("/api/admin/employees").param("role", "LOADER")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].username").value("loader01"));

        mvc.perform(get("/api/admin/employees").param("page", "0").param("size", "500")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(100))
                .andExpect(jsonPath("$.data.total").value(4));
    }

    // ---------------------------------------------------------------- system config

    @Test
    void sys_config_update_persists_and_is_audited() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        JsonNode before = getData(token, "/api/admin/sys-configs");
        assertThat(before.isArray()).isTrue();
        JsonNode cutoff = findConfig(before, "cutoff_time");
        assertThat(cutoff.path("configValue").asText()).isEqualTo("23:59");

        mvc.perform(put("/api/admin/sys-configs/cutoff_time")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"22:30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configKey").value("cutoff_time"))
                .andExpect(jsonPath("$.data.configValue").value("22:30"));

        JsonNode after = getData(token, "/api/admin/sys-configs");
        assertThat(findConfig(after, "cutoff_time").path("configValue").asText()).isEqualTo("22:30");

        JsonNode audit = getData(token, "/api/admin/audit-logs",
                "action", "CONFIG_UPDATE", "operatorId", "1");
        assertThat(audit.path("total").asLong()).isGreaterThanOrEqualTo(1);
        JsonNode latest = audit.path("records").get(0);
        assertThat(latest.path("action").asText()).isEqualTo("CONFIG_UPDATE");
        assertThat(latest.path("entity").asText()).isEqualTo("sys_config");
        assertThat(latest.path("beforeValue").asText()).contains("23:59");
        assertThat(latest.path("afterValue").asText()).contains("22:30");
    }

    @Test
    void missing_sys_config_returns_404() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(put("/api/admin/sys-configs/not_exists")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"x\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // ---------------------------------------------------------------- audit logs

    @Test
    void audit_logs_filter_by_action_operator_and_time() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        JsonNode byAction = getData(token, "/api/admin/audit-logs", "action", "ORDER_CANCEL");
        assertThat(byAction.path("total").asLong()).isEqualTo(1);
        JsonNode record = byAction.path("records").get(0);
        assertThat(record.path("action").asText()).isEqualTo("ORDER_CANCEL");
        assertThat(record.path("operatorId").asLong()).isEqualTo(2);

        JsonNode byOperator = getData(token, "/api/admin/audit-logs", "operatorId", "1");
        assertThat(byOperator.path("total").asLong()).isEqualTo(4);
        List<String> actions = new ArrayList<>();
        byOperator.path("records").forEach(node -> actions.add(node.path("action").asText()));
        assertThat(actions).containsExactly("PRODUCT_BATCH", "CONFIG_UPDATE", "STOCK_ADJUST", "PRICE_UPDATE");

        JsonNode future = getData(token, "/api/admin/audit-logs", "from", "2999-01-01");
        assertThat(future.path("total").asLong()).isZero();

        mvc.perform(get("/api/admin/audit-logs").param("from", "not-a-date")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    private JsonNode findConfig(JsonNode configs, String key) {
        for (JsonNode config : configs) {
            if (key.equals(config.path("configKey").asText())) {
                return config;
            }
        }
        throw new AssertionError("config not found: " + key);
    }
}
