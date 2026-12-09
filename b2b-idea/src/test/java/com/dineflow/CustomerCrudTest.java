package com.dineflow;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class CustomerCrudTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OrderMapper orderMapper;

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

    private Map<String, Object> newAddress(String detail, long regionId, boolean isDefault) {
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("name", "收货地址");
        address.put("detailAddress", detail);
        address.put("contactName", "收货人");
        address.put("phone", "13812345678");
        address.put("regionId", regionId);
        address.put("longitude", 118.712345);
        address.put("latitude", 32.045678);
        address.put("isDefault", isDefault);
        return address;
    }

    private long createCustomer(String token, String phone, Map<String, Object> address)
            throws Exception {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", "测试便利店");
        request.put("contactName", "测试老板");
        request.put("phone", phone);
        request.put("regionId", 1);
        request.put("businessOpenTime", "08:30");
        request.put("businessCloseTime", "21:30");
        request.put("remark", "测试客户");
        if (address != null) {
            request.put("address", address);
        }
        String response = mvc.perform(post("/api/admin/customers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(request)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data").path("id").asLong();
    }

    // ------------------------------------------------------------ create/login

    @Test
    void created_customer_with_address_can_login_with_phone_and_last_six_digits() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", "测试便利店");
        request.put("contactName", "测试老板");
        request.put("phone", "13812345678");
        request.put("regionId", 1);
        request.put("businessOpenTime", "08:30");
        request.put("businessCloseTime", "21:30");
        request.put("remark", "测试客户");
        request.put("address", newAddress("南京市测试路88号", 1, true));

        String created = mvc.perform(post("/api/admin/customers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value("测试便利店"))
                .andExpect(jsonPath("$.data.phone").value("13812345678"))
                .andExpect(jsonPath("$.data.regionId").value(1))
                .andExpect(jsonPath("$.data.regionName").value("城东"))
                .andExpect(jsonPath("$.data.status").value("ENABLED"))
                .andExpect(jsonPath("$.data.hasArrears").value(false))
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = json.readTree(created).path("data").path("id").asLong();

        JsonNode detail = getData(token, "/api/admin/customers/" + id);
        assertThat(detail.path("addresses").size()).isEqualTo(1);
        assertThat(detail.path("addresses").get(0).path("detailAddress").asText())
                .isEqualTo("南京市测试路88号");
        assertThat(detail.path("addresses").get(0).path("isDefault").asBoolean()).isTrue();
        assertThat(detail.path("prices").size()).isZero();
        assertThat(detail.path("recentOrders").size()).isZero();
        assertThat(detail.path("totalSpent").decimalValue()).isEqualByComparingTo("0.00");

        String customerToken = login("13812345678", "345678", "CUSTOMER");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.displayName").value("测试便利店"))
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));

        // Updating the customer with an embedded address syncs the existing default address.
        Map<String, Object> update = new LinkedHashMap<>();
        update.put("name", "测试便利店改");
        update.put("address", newAddress("南京市测试路99号", 2, true));
        mvc.perform(put("/api/admin/customers/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("测试便利店改"));

        JsonNode afterUpdate = getData(token, "/api/admin/customers/" + id);
        assertThat(afterUpdate.path("addresses").size()).isEqualTo(1);
        assertThat(afterUpdate.path("addresses").get(0).path("detailAddress").asText())
                .isEqualTo("南京市测试路99号");
        assertThat(afterUpdate.path("addresses").get(0).path("regionId").asLong()).isEqualTo(2);
    }

    @Test
    void duplicate_customer_phone_and_missing_region_are_rejected() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        Map<String, Object> duplicate = new LinkedHashMap<>();
        duplicate.put("name", "重复手机号");
        duplicate.put("phone", "13800000001");
        duplicate.put("regionId", 1);
        mvc.perform(post("/api/admin/customers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        Map<String, Object> missingRegion = new LinkedHashMap<>();
        missingRegion.put("name", "区域不存在");
        missingRegion.put("phone", "13899990000");
        missingRegion.put("regionId", 9999);
        mvc.perform(post("/api/admin/customers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(missingRegion)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ------------------------------------------------------------------- list

    @Test
    void customer_list_filters_by_keyword_region_status_and_arrears() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(get("/api/admin/customers").param("keyword", "13800000001")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].phone").value("13800000001"));

        mvc.perform(get("/api/admin/customers").param("keyword", "张记便利店02")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].name").value("张记便利店02"));

        mvc.perform(get("/api/admin/customers").param("regionId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(10))
                .andExpect(jsonPath("$.data.records[0].regionName").value("城东"));

        mvc.perform(get("/api/admin/customers").param("hasArrears", "true")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].name").value("张记便利店29"))
                .andExpect(jsonPath("$.data.records[0].hasArrears").value(true));

        mvc.perform(get("/api/admin/customers").param("status", "DISABLED")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(30));

        mvc.perform(get("/api/admin/customers").param("page", "2").param("size", "7")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.size").value(7))
                .andExpect(jsonPath("$.data.total").value(30))
                .andExpect(jsonPath("$.data.records.length()").value(7));
    }

    // ----------------------------------------------------------------- status

    @Test
    void disabled_customer_cannot_login_until_reenabled() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(patch("/api/admin/customers/1/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED"));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"13800000001\",\"password\":\"123456\",\"type\":\"CUSTOMER\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/api/admin/customers/1/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ENABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ENABLED"));

        assertThat(login("13800000001", "123456", "CUSTOMER")).isNotBlank();
    }

    @Test
    void reset_password_restores_last_six_digits_of_phone() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(post("/api/admin/customers/2/reset-password")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"13800000002\",\"password\":\"123456\",\"type\":\"CUSTOMER\"}"))
                .andExpect(status().isUnauthorized());

        assertThat(login("13800000002", "000002", "CUSTOMER")).isNotBlank();
    }

    // ----------------------------------------------------------------- detail

    @Test
    void detail_returns_addresses_prices_recent_orders_and_total_spent() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        String response = mvc.perform(get("/api/admin/customers/4")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(4))
                .andExpect(jsonPath("$.data.addresses.length()").value(1))
                .andExpect(jsonPath("$.data.prices.length()").value(2))
                .andExpect(jsonPath("$.data.recentOrders.length()").value(1))
                .andExpect(jsonPath("$.data.recentOrders[0].orderNo").value("DF202611100004"))
                .andExpect(jsonPath("$.data.recentOrders[0].status").value("PENDING_DELIVERY"))
                .andExpect(jsonPath("$.data.recentOrders[0].amount").isNumber())
                .andExpect(jsonPath("$.data.recentOrders[0].createdAt").exists())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode detail = json.readTree(response).path("data");
        BigDecimal expectedTotal = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                        .eq(Order::getCustomerId, 4L)
                        .eq(Order::getPayStatus, PayStatus.PAID.name()))
                .stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(expectedTotal).isGreaterThan(BigDecimal.ZERO);
        assertThat(detail.path("totalSpent").decimalValue()).isEqualByComparingTo(expectedTotal);

        JsonNode priceOfProduct4 = null;
        for (JsonNode price : detail.path("prices")) {
            if (price.path("productId").asLong() == 4L) {
                priceOfProduct4 = price;
            }
        }
        assertThat(priceOfProduct4).isNotNull();
        assertThat(priceOfProduct4.path("price").decimalValue()).isEqualByComparingTo("54.00");
        assertThat(priceOfProduct4.path("productName").asText()).isEqualTo("百事可乐 500ml");
    }

    @Test
    void missing_customer_returns_404() throws Exception {
        String token = login("admin", "123456", "ADMIN");
        mvc.perform(get("/api/admin/customers/9999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // ---------------------------------------------------------------- address

    @Test
    void setting_default_address_clears_other_defaults() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(post("/api/admin/customers/3/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(newAddress("南京市第二地址1号", 2, true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(true));

        String third = mvc.perform(post("/api/admin/customers/3/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(newAddress("南京市第二地址2号", 3, false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(false))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long thirdId = json.readTree(third).path("data").path("id").asLong();

        JsonNode beforeDefault = getData(token, "/api/admin/customers/3/addresses");
        assertThat(beforeDefault.size()).isEqualTo(3);
        assertThat(countDefaults(beforeDefault)).isEqualTo(1);

        mvc.perform(patch("/api/admin/customers/3/addresses/" + thirdId + "/default")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(true));

        JsonNode afterDefault = getData(token, "/api/admin/customers/3/addresses");
        assertThat(countDefaults(afterDefault)).isEqualTo(1);
        for (JsonNode address : afterDefault) {
            boolean expectedDefault = address.path("id").asLong() == thirdId;
            assertThat(address.path("isDefault").asBoolean()).isEqualTo(expectedDefault);
        }
    }

    @Test
    void address_delete_is_rejected_while_referenced_by_open_order() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        // Customer 1's address is referenced by a PENDING_PAYMENT order.
        mvc.perform(delete("/api/admin/customers/1/addresses/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        // Customer 8's address is only referenced by a COMPLETED order.
        mvc.perform(delete("/api/admin/customers/8/addresses/8")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        JsonNode remaining = getData(token, "/api/admin/customers/8/addresses");
        assertThat(remaining.size()).isZero();

        // Address ownership is enforced by the customer id in the path.
        mvc.perform(delete("/api/admin/customers/1/addresses/9")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void address_requires_region_and_coordinates() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        Map<String, Object> noCoordinates = new LinkedHashMap<>();
        noCoordinates.put("name", "缺经纬度");
        noCoordinates.put("detailAddress", "南京市无坐标路1号");
        noCoordinates.put("contactName", "张三");
        noCoordinates.put("phone", "13800000001");
        noCoordinates.put("regionId", 1);

        mvc.perform(post("/api/admin/customers/1/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(noCoordinates)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        Map<String, Object> badRegion = new LinkedHashMap<>(noCoordinates);
        badRegion.put("longitude", 118.7);
        badRegion.put("latitude", 32.0);
        badRegion.put("regionId", 9999);

        mvc.perform(post("/api/admin/customers/1/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(badRegion)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    private long countDefaults(JsonNode addresses) {
        long count = 0;
        for (JsonNode address : addresses) {
            if (address.path("isDefault").asBoolean()) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------ price

    @Test
    void single_price_upsert_and_clear_round_trip() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(put("/api/admin/customers/2/prices")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"price\":40.00,\"reason\":\"协议价\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.productId").value(1))
                .andExpect(jsonPath("$.data.price").value(40.00));

        mvc.perform(put("/api/admin/customers/2/prices")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"price\":39.50,\"reason\":\"协议价调整\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").value(39.50));

        JsonNode prices = getData(token, "/api/admin/customers/2/prices");
        assertThat(prices.size()).isEqualTo(3);
        assertThat(priceOf(prices, 1).path("price").decimalValue()).isEqualByComparingTo("39.50");
        assertThat(priceOf(prices, 1).path("productName").asText()).isEqualTo("可口可乐 500ml");
        assertThat(priceOf(prices, 1).path("basePrice").decimalValue()).isEqualByComparingTo("60.00");

        mvc.perform(delete("/api/admin/customers/2/prices")
                        .param("productId", "1")
                        .param("reason", "取消协议价")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertThat(getData(token, "/api/admin/customers/2/prices").size()).isEqualTo(2);

        mvc.perform(delete("/api/admin/customers/2/prices")
                        .param("reason", "清空全部专属价")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        assertThat(getData(token, "/api/admin/customers/2/prices").size()).isZero();
    }

    @Test
    void price_modification_requires_reason() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(put("/api/admin/customers/2/prices")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"price\":40.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mvc.perform(post("/api/admin/customers/2/prices/batch")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PERCENT\",\"percent\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        // Clear operations require a reason too, including when there is nothing to clear.
        mvc.perform(delete("/api/admin/customers/10/prices")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mvc.perform(delete("/api/admin/customers/10/prices")
                        .param("reason", "   ")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mvc.perform(delete("/api/admin/customers/10/prices")
                        .param("reason", "确认无专属价")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        JsonNode noOpAudit = getData(token, "/api/admin/audit-logs",
                "action", "PRICE_UPDATE", "operatorId", "1");
        JsonNode noOpLatest = noOpAudit.path("records").get(0);
        assertThat(noOpLatest.path("reason").asText()).isEqualTo("确认无专属价");
        assertThat(noOpLatest.path("targetId").asLong()).isEqualTo(10L);
        assertThat(noOpLatest.path("beforeValue").asText()).isEqualTo("[]");
        assertThat(noOpLatest.path("afterValue").asText()).isEqualTo("[]");
    }

    @Test
    void batch_percent_and_category_price_updates_change_overrides_and_write_audit() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(post("/api/admin/customers/2/prices/batch")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"PERCENT\",\"percent\":10,\"reason\":\"节日调价\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        JsonNode afterPercent = getData(token, "/api/admin/customers/2/prices");
        assertThat(afterPercent.size()).isEqualTo(2);
        assertThat(priceOf(afterPercent, 2).path("price").decimalValue()).isEqualByComparingTo("46.20");
        assertThat(priceOf(afterPercent, 6).path("price").decimalValue()).isEqualByComparingTo("72.60");

        mvc.perform(post("/api/admin/customers/2/prices/batch")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"CATEGORY\",\"categoryId\":1,\"reason\":\"恢复基础价\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        JsonNode afterCategory = getData(token, "/api/admin/customers/2/prices");
        assertThat(priceOf(afterCategory, 2).path("price").decimalValue()).isEqualByComparingTo("45.00");
        assertThat(priceOf(afterCategory, 6).path("price").decimalValue()).isEqualByComparingTo("72.60");

        JsonNode audit = getData(token, "/api/admin/audit-logs",
                "action", "PRICE_UPDATE", "operatorId", "1");
        JsonNode latest = audit.path("records").get(0);
        assertThat(latest.path("action").asText()).isEqualTo("PRICE_UPDATE");
        assertThat(latest.path("entity").asText()).isEqualTo("customer_price");
        assertThat(latest.path("targetId").asLong()).isEqualTo(2L);
        assertThat(latest.path("reason").asText()).isEqualTo("恢复基础价");
        assertThat(latest.path("beforeValue").asText()).contains("46.20");
        assertThat(latest.path("afterValue").asText()).contains("45.00");
    }

    private JsonNode priceOf(JsonNode prices, long productId) {
        for (JsonNode price : prices) {
            if (price.path("productId").asLong() == productId) {
                return price;
            }
        }
        throw new AssertionError("price not found for product " + productId);
    }

    // -------------------------------------------------------------- permission

    @Test
    void customer_role_cannot_access_admin_customer_endpoints() throws Exception {
        String token = login("13800000001", "123456", "CUSTOMER");

        mvc.perform(get("/api/admin/customers").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mvc.perform(get("/api/admin/customers/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mvc.perform(get("/api/admin/customers/1/addresses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mvc.perform(get("/api/admin/customers/1/prices")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }
}
