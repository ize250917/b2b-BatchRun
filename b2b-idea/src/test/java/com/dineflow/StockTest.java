package com.dineflow;

import com.dineflow.product.StockService;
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
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StockTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StockService stockService;

    private String login(String username, String password, String type) throws Exception {
        return TestAuthSupport.login(mvc, json, username, password, type);
    }

    private String body(Object value) throws Exception {
        return json.writeValueAsString(value);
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

    private JsonNode performOk(String token, MockHttpServletRequestBuilder request) throws Exception {
        String response = mvc.perform(request.header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    private Map<String, Object> adjustBody(Integer delta, String reason) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("delta", delta);
        request.put("reason", reason);
        return request;
    }

    private JsonNode adjust(String token, long productId, Integer delta, String reason) throws Exception {
        return performOk(token, post("/api/admin/products/" + productId + "/stock-adjust")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(adjustBody(delta, reason))));
    }

    private void assertAdjustRejected(String token, long productId, Integer delta, String reason,
                                      int expectedStatus, String expectedMessage) throws Exception {
        mvc.perform(post("/api/admin/products/" + productId + "/stock-adjust")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(adjustBody(delta, reason))))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.code").value(expectedStatus))
                .andExpect(jsonPath("$.message").value(expectedMessage));
    }

    // ------------------------------------------------------------- stock adjust

    @Test
    void stock_adjust_add_then_subtract_updates_stock_and_logs_before_after() throws Exception {
        String token = login("admin", "123456", "ADMIN");
        assertThat(getData(token, "/api/admin/products/1").path("stock").asInt()).isEqualTo(200);

        JsonNode afterAdd = adjust(token, 1L, 5, "补货入库");
        assertThat(afterAdd.asInt()).isEqualTo(205);
        assertThat(getData(token, "/api/admin/products/1").path("stock").asInt()).isEqualTo(205);

        JsonNode afterSubtract = adjust(token, 1L, -3, "盘点损耗");
        assertThat(afterSubtract.asInt()).isEqualTo(202);
        assertThat(getData(token, "/api/admin/products/1").path("stock").asInt()).isEqualTo(202);

        JsonNode logs = getData(token, "/api/admin/stock-logs",
                "productId", "1", "type", "ADJUST");
        assertThat(logs.path("total").asLong()).isEqualTo(2);

        JsonNode subtractLog = logs.path("records").get(0);
        assertThat(subtractLog.path("productId").asLong()).isEqualTo(1L);
        assertThat(subtractLog.path("productName").asText()).isEqualTo("可口可乐 500ml");
        assertThat(subtractLog.path("beforeStock").asInt()).isEqualTo(205);
        assertThat(subtractLog.path("afterStock").asInt()).isEqualTo(202);
        assertThat(subtractLog.path("delta").asInt()).isEqualTo(-3);
        assertThat(subtractLog.path("type").asText()).isEqualTo("ADJUST");
        assertThat(subtractLog.path("reason").asText()).isEqualTo("盘点损耗");
        assertThat(subtractLog.path("relatedNo").isNull()).isTrue();
        assertThat(subtractLog.path("operatorId").asLong()).isEqualTo(1L);
        assertThat(subtractLog.path("operatorName").asText()).isEqualTo("管理员");
        assertThat(subtractLog.path("createdAt").isNull()).isFalse();

        JsonNode addLog = logs.path("records").get(1);
        assertThat(addLog.path("beforeStock").asInt()).isEqualTo(200);
        assertThat(addLog.path("afterStock").asInt()).isEqualTo(205);
        assertThat(addLog.path("delta").asInt()).isEqualTo(5);
        assertThat(addLog.path("reason").asText()).isEqualTo("补货入库");
    }

    @Test
    void stock_adjust_below_zero_returns_409_and_leaves_stock_untouched() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        assertAdjustRejected(token, 2L, -301, "盘点亏损", 409, "库存不足");

        assertThat(getData(token, "/api/admin/products/2").path("stock").asInt()).isEqualTo(300);
        JsonNode logs = getData(token, "/api/admin/stock-logs", "productId", "2", "type", "ADJUST");
        assertThat(logs.path("total").asLong()).isZero();
    }

    @Test
    void stock_adjust_requires_reason_delta_and_existing_product() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        assertAdjustRejected(token, 1L, 1, "", 400, "调整原因不能为空");
        assertAdjustRejected(token, 1L, 1, "   ", 400, "调整原因不能为空");
        assertAdjustRejected(token, 1L, 1, null, 400, "调整原因不能为空");
        assertAdjustRejected(token, 1L, null, "补货入库", 400, "调整数量不能为空");
        assertAdjustRejected(token, 9999L, 1, "补货入库", 404, "商品不存在");

        assertThat(getData(token, "/api/admin/products/1").path("stock").asInt()).isEqualTo(200);
    }

    @Test
    void stock_adjust_writes_stock_adjust_audit_log() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        assertThat(adjust(token, 3L, 7, "补货入库").asInt()).isEqualTo(157);

        JsonNode audit = getData(token, "/api/admin/audit-logs",
                "action", "STOCK_ADJUST", "operatorId", "1", "size", "100");
        JsonNode latest = audit.path("records").get(0);
        assertThat(latest.path("action").asText()).isEqualTo("STOCK_ADJUST");
        assertThat(latest.path("entity").asText()).isEqualTo("product");
        assertThat(latest.path("targetId").asLong()).isEqualTo(3L);
        assertThat(latest.path("beforeValue").asText()).isEqualTo("{\"stock\":150}");
        assertThat(latest.path("afterValue").asText()).isEqualTo("{\"stock\":157}");
        assertThat(latest.path("reason").asText()).isEqualTo("补货入库");
    }

    @Test
    void service_adjust_records_related_no_for_order_flow() throws Exception {
        // Task 11/12 reuse this entry point with relatedNo = orderNo.
        int after = stockService.adjust(4L, -10, "订单支付扣减", 1L, "SO202611120001");
        assertThat(after).isEqualTo(110);

        String token = login("admin", "123456", "ADMIN");
        JsonNode logs = getData(token, "/api/admin/stock-logs",
                "productId", "4", "type", "ADJUST");
        assertThat(logs.path("total").asLong()).isEqualTo(1);
        JsonNode record = logs.path("records").get(0);
        assertThat(record.path("relatedNo").asText()).isEqualTo("SO202611120001");
        assertThat(record.path("operatorId").asLong()).isEqualTo(1L);
        assertThat(record.path("beforeStock").asInt()).isEqualTo(120);
        assertThat(record.path("afterStock").asInt()).isEqualTo(110);
        assertThat(record.path("delta").asInt()).isEqualTo(-10);
    }

    // ---------------------------------------------------------------- low stock

    @Test
    void low_stock_endpoint_returns_products_at_or_below_threshold() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        // Seeded products all have stock above their warning threshold.
        JsonNode empty = getData(token, "/api/admin/products/low-stock");
        assertThat(empty.isArray()).isTrue();
        assertThat(empty.size()).isZero();

        assertThat(adjust(token, 12L, -55, "盘点损耗").asInt()).isEqualTo(5);
        assertThat(adjust(token, 11L, -62, "盘点损耗").asInt()).isEqualTo(8);

        JsonNode low = getData(token, "/api/admin/products/low-stock");
        assertThat(low.size()).isEqualTo(2);
        // Sorted by stock ascending: product 12 (stock 5) then product 11 (stock 8).
        assertThat(low.get(0).path("id").asLong()).isEqualTo(12L);
        assertThat(low.get(0).path("stock").asInt()).isEqualTo(5);
        assertThat(low.get(0).path("warningThreshold").asInt()).isEqualTo(10);
        assertThat(low.get(1).path("id").asLong()).isEqualTo(11L);
        assertThat(low.get(1).path("stock").asInt()).isEqualTo(8);
        for (JsonNode record : low) {
            assertThat(record.path("stock").asInt())
                    .isLessThanOrEqualTo(record.path("warningThreshold").asInt());
        }
        assertThat(findByIdQuietly(low, 1L)).isNull();

        // The literal route must not be swallowed by GET /api/admin/products/{id}.
        assertThat(getData(token, "/api/admin/products/12").path("id").asLong()).isEqualTo(12L);
    }

    private JsonNode findByIdQuietly(JsonNode records, long id) {
        for (JsonNode record : records) {
            if (record.path("id").asLong() == id) {
                return record;
            }
        }
        return null;
    }

    // -------------------------------------------------------------- stock logs

    @Test
    void stock_log_query_filters_by_product_type_time_and_pages() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        JsonNode all = getData(token, "/api/admin/stock-logs", "size", "2");
        assertThat(all.path("page").asInt()).isEqualTo(1);
        assertThat(all.path("size").asInt()).isEqualTo(2);
        assertThat(all.path("total").asLong()).isEqualTo(5);
        assertThat(all.path("records").size()).isEqualTo(2);

        JsonNode byType = getData(token, "/api/admin/stock-logs", "type", "ORDER");
        assertThat(byType.path("total").asLong()).isEqualTo(3);
        for (JsonNode record : byType.path("records")) {
            assertThat(record.path("type").asText()).isEqualTo("ORDER");
        }

        // Lower-case type is normalized before matching.
        JsonNode lowerCaseType = getData(token, "/api/admin/stock-logs",
                "productId", "3", "type", "adjust");
        assertThat(lowerCaseType.path("total").asLong()).isEqualTo(1);
        JsonNode seededAdjust = lowerCaseType.path("records").get(0);
        assertThat(seededAdjust.path("beforeStock").asInt()).isEqualTo(150);
        assertThat(seededAdjust.path("afterStock").asInt()).isEqualTo(149);
        assertThat(seededAdjust.path("reason").asText()).isEqualTo("盘点损耗");

        JsonNode replenish = getData(token, "/api/admin/stock-logs", "productId", "5");
        assertThat(replenish.path("total").asLong()).isEqualTo(1);
        assertThat(replenish.path("records").get(0).path("type").asText()).isEqualTo("REPLENISH");
        assertThat(replenish.path("records").get(0).path("delta").asInt()).isEqualTo(10);
        assertThat(replenish.path("records").get(0).path("relatedNo").isNull()).isTrue();
        assertThat(replenish.path("records").get(0).path("operatorName").asText()).isEqualTo("管理员");

        JsonNode inRange = getData(token, "/api/admin/stock-logs",
                "from", "2000-01-01", "to", "2099-12-31");
        assertThat(inRange.path("total").asLong()).isEqualTo(5);

        JsonNode future = getData(token, "/api/admin/stock-logs", "from", "2099-01-01");
        assertThat(future.path("total").asLong()).isZero();

        mvc.perform(get("/api/admin/stock-logs")
                        .param("from", "not-a-date")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("时间格式不正确"));
    }

    // ---------------------------------------------------------------- security

    @Test
    void stock_endpoints_enforce_owner_or_dispatcher_role() throws Exception {
        String customer = login("13800000001", "123456", "CUSTOMER");

        mvc.perform(get("/api/admin/products/low-stock")
                        .header("Authorization", "Bearer " + customer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
        mvc.perform(get("/api/admin/stock-logs")
                        .header("Authorization", "Bearer " + customer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
        mvc.perform(post("/api/admin/products/1/stock-adjust")
                        .header("Authorization", "Bearer " + customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(adjustBody(1, "越权调整"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        String dispatcher = login("dispatcher", "123456", "ADMIN");
        JsonNode logs = getData(dispatcher, "/api/admin/stock-logs");
        assertThat(logs.path("total").asLong()).isEqualTo(5);
    }
}
