package com.dineflow;

import com.dineflow.dispatch.entity.DeliveryWave;
import com.dineflow.dispatch.mapper.DeliveryWaveMapper;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.review.entity.DeliveryReview;
import com.dineflow.review.mapper.DeliveryReviewMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"app.cache.enabled=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RedisCacheTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OrderMapper orderMapper;
    @Autowired DeliveryWaveMapper waveMapper;
    @Autowired DeliveryReviewMapper reviewMapper;
    @Autowired StringRedisTemplate redisTemplate;

    // ------------------------------------------------------------ helpers

    @BeforeEach
    @AfterEach
    void clearCacheKeys() {
        for (String pattern : List.of("task:status:*", "review:summary:vehicle:*")) {
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        }
    }

    private String customerToken(long customerNo) throws Exception {
        return TestAuthSupport.login(mvc, json, String.format("138%08d", customerNo), "123456", "CUSTOMER");
    }

    private String adminToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "admin", "123456", "ADMIN");
    }

    private DeliveryWave createWave(Long vehicleId, Long driverId) {
        DeliveryWave wave = new DeliveryWave();
        wave.setWaveNo("WVTEST" + System.nanoTime());
        wave.setDeliveryDate(LocalDate.now());
        wave.setRegionId(1L);
        wave.setVehicleId(vehicleId);
        wave.setDriverId(driverId);
        wave.setOrderCount(1);
        wave.setTotalBoxes(0);
        wave.setTotalWeightKg(BigDecimal.ZERO);
        wave.setTotalVolumeM3(BigDecimal.ZERO);
        wave.setLoadedCount(0);
        wave.setLoadingRate(BigDecimal.ZERO);
        wave.setStatus("READY");
        wave.setAlgorithmDegraded(false);
        wave.setVersion(0);
        wave.setCreatedAt(LocalDateTime.now());
        waveMapper.insert(wave);
        return wave;
    }

    private Order createOrder(long customerId, String status, Long waveId) {
        Order order = new Order();
        order.setOrderNo("RCTEST" + System.nanoTime());
        order.setCustomerId(customerId);
        order.setAddressId(customerId);
        order.setAddressSnapshot("测试地址");
        order.setContactNameSnapshot("测试联系人");
        order.setContactPhoneSnapshot("13800000001");
        order.setRegionId(1L);
        order.setStatus(status);
        order.setPayStatus("PENDING_PAYMENT".equals(status) ? "UNPAID" : "PAID");
        order.setDeliveryDate(LocalDate.now());
        order.setWaveId(waveId);
        order.setTotalAmount(new BigDecimal("20.00"));
        order.setTotalBoxes(2);
        order.setTotalWeightKg(new BigDecimal("5.00"));
        order.setTotalVolumeM3(new BigDecimal("0.200"));
        order.setEquivalentTotal(new BigDecimal("2.00"));
        order.setPushed(waveId != null);
        order.setOrigin("CUSTOMER");
        order.setVersion(0);
        order.setCreatedAt(LocalDateTime.now());
        orderMapper.insert(order);
        return order;
    }

    private JsonNode getData(String token, String url, String... params) throws Exception {
        var request = get(url).header("Authorization", "Bearer " + token);
        for (int i = 0; i + 1 < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        String response = mvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    // -------------------------------------------------------------- tests

    @Test
    void orderDetailIsCachedAndInvalidatedOnStatusChange() throws Exception {
        String adminToken = adminToken();
        Order order = createOrder(1L, "PENDING_ASSIGN", null);
        String key = "task:status:" + order.getId();

        // 第一次查询：查库并写入缓存，缓存带过期时间
        JsonNode first = getData(adminToken, "/api/admin/tasks/" + order.getId());
        assertThat(first.path("task").path("remark").isNull()).isTrue();
        assertThat(redisTemplate.hasKey(key)).isTrue();
        assertThat(redisTemplate.getExpire(key)).isGreaterThan(0);

        // 绕过缓存直接改库，第二次查询仍返回缓存中的旧值，证明命中缓存
        order.setRemark("直接改库");
        orderMapper.updateById(order);
        JsonNode cached = getData(adminToken, "/api/admin/tasks/" + order.getId());
        assertThat(cached.path("task").path("remark").isNull()).isTrue();

        // 通过业务接口改状态：缓存被删除，后续查询拿到最新数据
        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"CANCELED\",\"reason\":\"不需要了\"}"))
                .andExpect(status().isOk());

        JsonNode fresh = getData(adminToken, "/api/admin/tasks/" + order.getId());
        assertThat(fresh.path("task").path("status").asText()).isEqualTo("CANCELED");
        assertThat(fresh.path("task").path("remark").asText()).isEqualTo("直接改库");
    }

    @Test
    void unknownOrderCachesNullWithShortTtl() throws Exception {
        String adminToken = adminToken();
        long missingId = 888_888_888L;
        String key = "task:status:" + missingId;

        mvc.perform(get("/api/admin/tasks/" + missingId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        assertThat(redisTemplate.hasKey(key)).isTrue();
        Long expire = redisTemplate.getExpire(key);
        assertThat(expire).isGreaterThan(0);
        assertThat(expire).isLessThanOrEqualTo(60);

        mvc.perform(get("/api/admin/tasks/" + missingId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void mobileCancelInvalidatesOrderDetailCache() throws Exception {
        String customerToken = customerToken(1);
        Order order = createOrder(1L, "PENDING_PAYMENT", null);
        String key = "task:status:" + order.getId();

        getData(customerToken, "/api/mobile/orders/" + order.getId());
        assertThat(redisTemplate.hasKey(key)).isTrue();

        mvc.perform(delete("/api/mobile/orders/" + order.getId())
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        assertThat(redisTemplate.hasKey(key)).isFalse();
        JsonNode detail = getData(customerToken, "/api/mobile/orders/" + order.getId());
        assertThat(detail.path("task").path("status").asText()).isEqualTo("CANCELED");
    }

    @Test
    void reviewCreationInvalidatesDetailAndSummaryCache() throws Exception {
        String customerToken = customerToken(1);
        String adminToken = adminToken();
        long vehicleId = 9101L;
        DeliveryWave wave = createWave(vehicleId, 3L);
        Order order = createOrder(1L, "COMPLETED", wave.getId());
        String detailKey = "task:status:" + order.getId();
        String vehicleSummaryKey = "review:summary:vehicle:" + vehicleId;
        String allSummaryKey = "review:summary:vehicle:all";

        // 预热缓存：订单详情 + 按车辆汇总 + 全部汇总
        JsonNode detailBefore = getData(customerToken, "/api/mobile/orders/" + order.getId());
        assertThat(detailBefore.path("review").isNull()).isTrue();
        JsonNode vehicleSummary = getData(adminToken, "/api/admin/reviews/summary",
                "vehicleId", String.valueOf(vehicleId));
        assertThat(vehicleSummary.path("totalCount").asLong()).isZero();
        getData(adminToken, "/api/admin/reviews/summary");
        assertThat(redisTemplate.hasKey(detailKey)).isTrue();
        assertThat(redisTemplate.hasKey(vehicleSummaryKey)).isTrue();
        assertThat(redisTemplate.hasKey(allSummaryKey)).isTrue();

        // 新增评价：三处缓存都应失效
        mvc.perform(post("/api/mobile/orders/" + order.getId() + "/review")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"content\":\"很准时\",\"tags\":\"准时\"}"))
                .andExpect(status().isOk());

        assertThat(redisTemplate.hasKey(detailKey)).isFalse();
        assertThat(redisTemplate.hasKey(vehicleSummaryKey)).isFalse();
        assertThat(redisTemplate.hasKey(allSummaryKey)).isFalse();

        // 再次查询拿到新数据
        JsonNode detailAfter = getData(customerToken, "/api/mobile/orders/" + order.getId());
        assertThat(detailAfter.path("review").path("rating").asInt()).isEqualTo(5);
        JsonNode summaryAfter = getData(adminToken, "/api/admin/reviews/summary",
                "vehicleId", String.valueOf(vehicleId));
        assertThat(summaryAfter.path("totalCount").asLong()).isEqualTo(1L);
        assertThat(summaryAfter.path("averageRating").decimalValue()).isEqualByComparingTo("5");
    }

    @Test
    void reviewSummaryIsServedFromCache() throws Exception {
        long vehicleId = 9202L;
        String adminToken = adminToken();
        DeliveryWave wave = createWave(vehicleId, 3L);
        Order order = createOrder(1L, "COMPLETED", wave.getId());
        String key = "review:summary:vehicle:" + vehicleId;

        JsonNode first = getData(adminToken, "/api/admin/reviews/summary",
                "vehicleId", String.valueOf(vehicleId));
        assertThat(first.path("totalCount").asLong()).isZero();
        assertThat(redisTemplate.hasKey(key)).isTrue();

        // 绕过评价服务直接插库，汇总仍命中缓存
        DeliveryReview review = new DeliveryReview();
        review.setOrderId(order.getId());
        review.setCustomerId(1L);
        review.setVehicleId(vehicleId);
        review.setDriverId(3L);
        review.setRating(5);
        review.setContent("直插");
        review.setCreatedAt(LocalDateTime.now());
        reviewMapper.insert(review);

        JsonNode cached = getData(adminToken, "/api/admin/reviews/summary",
                "vehicleId", String.valueOf(vehicleId));
        assertThat(cached.path("totalCount").asLong()).isZero();
    }
}
