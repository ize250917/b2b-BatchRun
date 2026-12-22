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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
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
class ProductCrudTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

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

    private Map<String, Object> categoryBody(String name, int sort) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", name);
        request.put("sort", sort);
        return request;
    }

    private Map<String, Object> productBody(String name, String barcode, long categoryId) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("categoryId", categoryId);
        request.put("name", name);
        request.put("barcode", barcode);
        request.put("imageUrl", "/images/products/test.svg");
        request.put("unit", "箱");
        request.put("spec", "12瓶/箱");
        request.put("conversionRate", 12);
        request.put("minOrderQty", 2);
        request.put("stepQty", 1);
        request.put("boxWeightKg", new BigDecimal("5.50"));
        request.put("boxVolumeM3", new BigDecimal("0.030"));
        request.put("basePrice", new BigDecimal("88.50"));
        request.put("stock", 50);
        request.put("warningThreshold", 10);
        request.put("status", "ON_SALE");
        return request;
    }

    private long createProduct(String token, Map<String, Object> request) throws Exception {
        JsonNode data = performOk(token, post("/api/admin/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(request)));
        return data.path("id").asLong();
    }

    private long createCategory(String token, String name, int sort) throws Exception {
        JsonNode data = performOk(token, post("/api/admin/product-categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(categoryBody(name, sort))));
        return data.path("id").asLong();
    }

    private JsonNode findById(JsonNode records, long id) {
        for (JsonNode record : records) {
            if (record.path("id").asLong() == id) {
                return record;
            }
        }
        throw new AssertionError("record not found: " + id);
    }

    // ----------------------------------------------------------------- category

    @Test
    void category_crud_round_trip_with_product_counts() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        JsonNode categories = getData(token, "/api/admin/product-categories");
        assertThat(categories.size()).isEqualTo(3);
        assertThat(findById(categories, 1).path("name").asText()).isEqualTo("饮料");
        assertThat(findById(categories, 1).path("productCount").asLong()).isEqualTo(4);
        assertThat(findById(categories, 2).path("productCount").asLong()).isEqualTo(4);
        assertThat(findById(categories, 3).path("productCount").asLong()).isEqualTo(4);
        assertThat(findById(categories, 1).path("status").asText()).isEqualTo("ENABLED");

        JsonNode created = performOk(token, post("/api/admin/product-categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(categoryBody("酒水", 4))));
        long categoryId = created.path("id").asLong();
        assertThat(created.path("name").asText()).isEqualTo("酒水");
        assertThat(created.path("status").asText()).isEqualTo("ENABLED");
        assertThat(created.path("productCount").asLong()).isZero();

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("name", "酒水饮料");
        update.put("sort", 5);
        update.put("status", "DISABLED");
        JsonNode updated = performOk(token, put("/api/admin/product-categories/" + categoryId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(update)));
        assertThat(updated.path("name").asText()).isEqualTo("酒水饮料");
        assertThat(updated.path("sort").asInt()).isEqualTo(5);
        assertThat(updated.path("status").asText()).isEqualTo("DISABLED");

        JsonNode afterUpdate = getData(token, "/api/admin/product-categories");
        assertThat(afterUpdate.size()).isEqualTo(4);
        assertThat(findById(afterUpdate, categoryId).path("name").asText()).isEqualTo("酒水饮料");

        performOk(token, delete("/api/admin/product-categories/" + categoryId));
        assertThat(getData(token, "/api/admin/product-categories").size()).isEqualTo(3);
    }

    @Test
    void category_with_products_cannot_be_deleted_or_disabled() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(delete("/api/admin/product-categories/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        mvc.perform(patch("/api/admin/product-categories/1/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        Map<String, Object> disableViaUpdate = new LinkedHashMap<>();
        disableViaUpdate.put("status", "DISABLED");
        mvc.perform(put("/api/admin/product-categories/2")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(disableViaUpdate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        // An empty category can be disabled and re-enabled.
        long emptyId = createCategory(token, "空分类", 9);
        JsonNode disabled = performOk(token, patch("/api/admin/product-categories/" + emptyId + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DISABLED\"}"));
        assertThat(disabled.path("status").asText()).isEqualTo("DISABLED");
        JsonNode enabled = performOk(token, patch("/api/admin/product-categories/" + emptyId + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ENABLED\"}"));
        assertThat(enabled.path("status").asText()).isEqualTo("ENABLED");
    }

    // ------------------------------------------------------------------ product

    @Test
    void product_crud_round_trip() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        long id = createProduct(token, productBody("测试商品", "T100", 1));

        JsonNode detail = getData(token, "/api/admin/products/" + id);
        assertThat(detail.path("categoryId").asLong()).isEqualTo(1);
        assertThat(detail.path("categoryName").asText()).isEqualTo("饮料");
        assertThat(detail.path("name").asText()).isEqualTo("测试商品");
        assertThat(detail.path("barcode").asText()).isEqualTo("T100");
        assertThat(detail.path("unit").asText()).isEqualTo("箱");
        assertThat(detail.path("spec").asText()).isEqualTo("12瓶/箱");
        assertThat(detail.path("conversionRate").asInt()).isEqualTo(12);
        assertThat(detail.path("minOrderQty").asInt()).isEqualTo(2);
        assertThat(detail.path("stepQty").asInt()).isEqualTo(1);
        assertThat(detail.path("boxWeightKg").decimalValue()).isEqualByComparingTo("5.50");
        assertThat(detail.path("boxVolumeM3").decimalValue()).isEqualByComparingTo("0.030");
        assertThat(detail.path("basePrice").decimalValue()).isEqualByComparingTo("88.50");
        assertThat(detail.path("stock").asInt()).isEqualTo(50);
        assertThat(detail.path("warningThreshold").asInt()).isEqualTo(10);
        assertThat(detail.path("status").asText()).isEqualTo("ON_SALE");

        JsonNode listed = getData(token, "/api/admin/products", "keyword", "T100");
        assertThat(listed.path("total").asLong()).isEqualTo(1);
        assertThat(listed.path("records").get(0).path("id").asLong()).isEqualTo(id);
        assertThat(listed.path("records").get(0).path("categoryName").asText()).isEqualTo("饮料");

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("name", "测试商品改");
        update.put("basePrice", new BigDecimal("99.00"));
        update.put("minOrderQty", 3);
        update.put("categoryId", 3);
        JsonNode updated = performOk(token, put("/api/admin/products/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(update)));
        assertThat(updated.path("name").asText()).isEqualTo("测试商品改");
        assertThat(updated.path("basePrice").decimalValue()).isEqualByComparingTo("99.00");
        assertThat(updated.path("minOrderQty").asInt()).isEqualTo(3);
        assertThat(updated.path("categoryId").asLong()).isEqualTo(3);
        assertThat(updated.path("barcode").asText()).isEqualTo("T100");
        assertThat(updated.path("status").asText()).isEqualTo("ON_SALE");

        JsonNode offSale = performOk(token, patch("/api/admin/products/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"OFF_SALE\"}"));
        assertThat(offSale.path("status").asText()).isEqualTo("OFF_SALE");

        mvc.perform(get("/api/admin/products/9999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void product_update_rejects_direct_stock_changes_but_other_fields_still_work() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        long id = createProduct(token, productBody("库存商品", "S001", 1));
        assertThat(getData(token, "/api/admin/products/" + id).path("stock").asInt()).isEqualTo(50);

        Map<String, Object> stockUpdate = new LinkedHashMap<>();
        stockUpdate.put("stock", 80);
        mvc.perform(put("/api/admin/products/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(stockUpdate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("库存请通过库存调整接口修改"));

        assertThat(getData(token, "/api/admin/products/" + id).path("stock").asInt()).isEqualTo(50);

        Map<String, Object> nameUpdate = new LinkedHashMap<>();
        nameUpdate.put("name", "库存商品改");
        JsonNode updated = performOk(token, put("/api/admin/products/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(nameUpdate)));
        assertThat(updated.path("name").asText()).isEqualTo("库存商品改");
        assertThat(updated.path("stock").asInt()).isEqualTo(50);
        assertThat(getData(token, "/api/admin/products/" + id).path("stock").asInt()).isEqualTo(50);
    }

    @Test
    void copy_product_appends_suffix_and_resets_stock() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        JsonNode copy = performOk(token, post("/api/admin/products/12/copy"));
        assertThat(copy.path("id").asLong()).isNotEqualTo(12L);
        assertThat(copy.path("name").asText()).isEqualTo("舒肤佳香皂（副本）");
        assertThat(copy.path("barcode").asText()).isEqualTo("P012-COPY");
        assertThat(copy.path("stock").asInt()).isZero();
        assertThat(copy.path("categoryId").asLong()).isEqualTo(3);
        assertThat(copy.path("basePrice").decimalValue()).isEqualByComparingTo("90.00");

        JsonNode original = getData(token, "/api/admin/products/12");
        assertThat(original.path("stock").asInt()).isEqualTo(60);
        assertThat(original.path("name").asText()).isEqualTo("舒肤佳香皂");
        assertThat(original.path("barcode").asText()).isEqualTo("P012");

        JsonNode searched = getData(token, "/api/admin/products", "keyword", "P012-COPY");
        assertThat(searched.path("total").asLong()).isEqualTo(1);
    }

    @Test
    void batch_price_category_and_status_updates_take_effect_and_write_audit() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        Map<String, Object> priceBatch = new LinkedHashMap<>();
        priceBatch.put("ids", List.of(1, 2));
        priceBatch.put("action", "PRICE");
        priceBatch.put("value", new BigDecimal("66.00"));
        performOk(token, post("/api/admin/products/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(priceBatch)));
        assertThat(getData(token, "/api/admin/products/1").path("basePrice").decimalValue())
                .isEqualByComparingTo("66.00");
        assertThat(getData(token, "/api/admin/products/2").path("basePrice").decimalValue())
                .isEqualByComparingTo("66.00");
        assertThat(getData(token, "/api/admin/products/3").path("basePrice").decimalValue())
                .isEqualByComparingTo("42.00");

        Map<String, Object> categoryBatch = new LinkedHashMap<>();
        categoryBatch.put("ids", List.of(1));
        categoryBatch.put("action", "CATEGORY");
        categoryBatch.put("value", 2);
        performOk(token, post("/api/admin/products/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(categoryBatch)));
        JsonNode moved = getData(token, "/api/admin/products/1");
        assertThat(moved.path("categoryId").asLong()).isEqualTo(2);
        assertThat(moved.path("categoryName").asText()).isEqualTo("食品");

        Map<String, Object> statusBatch = new LinkedHashMap<>();
        statusBatch.put("ids", List.of(1, 2));
        statusBatch.put("action", "STATUS");
        statusBatch.put("value", "OFF_SALE");
        performOk(token, post("/api/admin/products/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(statusBatch)));
        assertThat(getData(token, "/api/admin/products/1").path("status").asText())
                .isEqualTo("OFF_SALE");
        assertThat(getData(token, "/api/admin/products/2").path("status").asText())
                .isEqualTo("OFF_SALE");

        JsonNode audit = getData(token, "/api/admin/audit-logs",
                "action", "PRODUCT_BATCH", "operatorId", "1");
        assertThat(audit.path("total").asLong()).isGreaterThanOrEqualTo(4);
        JsonNode latest = audit.path("records").get(0);
        assertThat(latest.path("action").asText()).isEqualTo("PRODUCT_BATCH");
        assertThat(latest.path("entity").asText()).isEqualTo("product");
    }

    @Test
    void low_stock_filter_only_returns_products_at_or_below_threshold() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        Map<String, Object> low = productBody("低库存商品", "LOW001", 1);
        low.put("stock", 5);
        low.put("warningThreshold", 10);
        long lowId = createProduct(token, low);

        Map<String, Object> healthy = productBody("充足库存商品", "HIGH001", 1);
        healthy.put("stock", 100);
        healthy.put("warningThreshold", 10);
        long healthyId = createProduct(token, healthy);

        JsonNode lowStock = getData(token, "/api/admin/products", "lowStock", "true", "size", "100");
        assertThat(lowStock.path("records").size()).isGreaterThan(0);
        for (JsonNode record : lowStock.path("records")) {
            assertThat(record.path("stock").asInt())
                    .isLessThanOrEqualTo(record.path("warningThreshold").asInt());
        }
        findById(lowStock.path("records"), lowId);

        for (JsonNode record : lowStock.path("records")) {
            assertThat(record.path("id").asLong()).isNotEqualTo(healthyId);
        }

        JsonNode all = getData(token, "/api/admin/products", "size", "100");
        findById(all.path("records"), lowId);
        findById(all.path("records"), healthyId);
    }

    @Test
    void product_list_filters_by_keyword_category_status_and_pages() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        JsonNode byName = getData(token, "/api/admin/products", "keyword", "可口可乐");
        assertThat(byName.path("total").asLong()).isEqualTo(1);
        assertThat(byName.path("records").get(0).path("name").asText()).isEqualTo("可口可乐 500ml");

        JsonNode byBarcode = getData(token, "/api/admin/products", "keyword", "P005");
        assertThat(byBarcode.path("total").asLong()).isEqualTo(1);
        assertThat(byBarcode.path("records").get(0).path("barcode").asText()).isEqualTo("P005");

        JsonNode byCategory = getData(token, "/api/admin/products", "categoryId", "2");
        assertThat(byCategory.path("total").asLong()).isEqualTo(4);
        for (JsonNode record : byCategory.path("records")) {
            assertThat(record.path("categoryId").asLong()).isEqualTo(2);
        }

        JsonNode byStatus = getData(token, "/api/admin/products", "status", "ON_SALE");
        assertThat(byStatus.path("total").asLong()).isEqualTo(12);

        mvc.perform(get("/api/admin/products")
                        .param("page", "2").param("size", "5")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.size").value(5))
                .andExpect(jsonPath("$.data.total").value(12))
                .andExpect(jsonPath("$.data.records.length()").value(5));
    }

    @Test
    void product_create_validates_required_and_non_negative_values() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(productBody("  ", "B001", 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        assertCreateRejected(token, "minOrderQty", 0);
        assertCreateRejected(token, "stepQty", 0);
        assertCreateRejected(token, "conversionRate", 0);
        assertCreateRejected(token, "basePrice", new BigDecimal("-0.01"));
        assertCreateRejected(token, "boxWeightKg", new BigDecimal("-0.01"));
        assertCreateRejected(token, "boxVolumeM3", new BigDecimal("-0.001"));

        Map<String, Object> missingCategory = productBody("分类不存在", "B002", 9999);
        mvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(missingCategory)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mvc.perform(patch("/api/admin/products/1/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SOLD_OUT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        Map<String, Object> badBatch = new LinkedHashMap<>();
        badBatch.put("ids", List.of(1));
        badBatch.put("action", "UNKNOWN");
        badBatch.put("value", 1);
        mvc.perform(post("/api/admin/products/batch")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(badBatch)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    private void assertCreateRejected(String token, String field, Object value) throws Exception {
        Map<String, Object> request = productBody("非法商品", "BAD-" + field, 1);
        request.put(field, value);
        mvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void customer_role_cannot_access_admin_product_endpoints() throws Exception {
        String token = login("13800000001", "123456", "CUSTOMER");

        mvc.perform(get("/api/admin/product-categories").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mvc.perform(get("/api/admin/products").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(productBody("越权商品", "X001", 1))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void product_equivalent_factor_defaults_to_one() throws Exception {
        String token = login("admin", "123456", "ADMIN");
        long id = createProduct(token, productBody("默认当量商品", "EQ001", 1));

        JsonNode detail = getData(token, "/api/admin/products/" + id);
        assertThat(detail.path("equivalentFactor").decimalValue()).isEqualByComparingTo("1");
    }

    @Test
    void product_equivalent_factor_can_be_created_updated_and_copied() throws Exception {
        String token = login("admin", "123456", "ADMIN");
        Map<String, Object> create = productBody("大件商品", "EQ002", 1);
        create.put("equivalentFactor", new BigDecimal("8"));
        JsonNode created = performOk(token, post("/api/admin/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(create)));
        long id = created.path("id").asLong();
        assertThat(created.path("equivalentFactor").decimalValue()).isEqualByComparingTo("8");
        assertThat(getData(token, "/api/admin/products/" + id).path("equivalentFactor").decimalValue())
                .isEqualByComparingTo("8");

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("equivalentFactor", new BigDecimal("3"));
        JsonNode updated = performOk(token, put("/api/admin/products/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(update)));
        assertThat(updated.path("equivalentFactor").decimalValue()).isEqualByComparingTo("3");

        JsonNode copy = performOk(token, post("/api/admin/products/" + id + "/copy"));
        assertThat(copy.path("equivalentFactor").decimalValue()).isEqualByComparingTo("3");
    }

    @Test
    void product_equivalent_factor_rejects_zero_and_negative() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        Map<String, Object> zero = productBody("零当量商品", "EQ003", 1);
        zero.put("equivalentFactor", BigDecimal.ZERO);
        mvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(zero)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        Map<String, Object> negative = productBody("负当量商品", "EQ004", 1);
        negative.put("equivalentFactor", new BigDecimal("-1"));
        mvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(negative)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        long id = createProduct(token, productBody("修改当量商品", "EQ005", 1));
        Map<String, Object> updateZero = new LinkedHashMap<>();
        updateZero.put("equivalentFactor", BigDecimal.ZERO);
        mvc.perform(put("/api/admin/products/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(updateZero)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
        assertThat(getData(token, "/api/admin/products/" + id).path("equivalentFactor").decimalValue())
                .isEqualByComparingTo("1");
    }
}
