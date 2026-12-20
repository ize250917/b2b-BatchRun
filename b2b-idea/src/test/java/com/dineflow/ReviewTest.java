package com.dineflow;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.customer.entity.Customer;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.dispatch.entity.DeliveryWave;
import com.dineflow.dispatch.entity.Vehicle;
import com.dineflow.dispatch.mapper.DeliveryWaveMapper;
import com.dineflow.dispatch.mapper.VehicleMapper;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.review.entity.DeliveryReview;
import com.dineflow.review.mapper.DeliveryReviewMapper;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.EmployeeMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
class ReviewTest {

    private static final long VEHICLE_ID = 2L;
    private static final long DRIVER_ID = 3L;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OrderMapper orderMapper;
    @Autowired DeliveryWaveMapper waveMapper;
    @Autowired DeliveryReviewMapper reviewMapper;
    @Autowired CustomerMapper customerMapper;
    @Autowired VehicleMapper vehicleMapper;
    @Autowired EmployeeMapper employeeMapper;

    // ------------------------------------------------------------ helpers

    private String customerToken(long customerNo) throws Exception {
        return TestAuthSupport.login(mvc, json, String.format("138%08d", customerNo), "123456", "CUSTOMER");
    }

    private String adminToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "admin", "123456", "ADMIN");
    }

    private String dispatcherToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "dispatcher", "123456", "ADMIN");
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
        order.setOrderNo("RVTEST" + System.nanoTime());
        order.setCustomerId(customerId);
        order.setAddressId(customerId);
        order.setAddressSnapshot("测试地址");
        order.setContactNameSnapshot("测试联系人");
        order.setContactPhoneSnapshot("13800000001");
        order.setRegionId(1L);
        order.setStatus(status);
        order.setPayStatus("PENDING_PAYMENT".equals(status) ? "UNPAID" : "PAID");
        order.setDeliveryDate(LocalDate.now().minusDays(1));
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

    private ResultActions postReview(String token, long orderId, Object body) throws Exception {
        return mvc.perform(post("/api/mobile/orders/" + orderId + "/review")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    private Map<String, Object> reviewBody(Integer rating, String content, String tags) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (rating != null) {
            body.put("rating", rating);
        }
        if (content != null) {
            body.put("content", content);
        }
        if (tags != null) {
            body.put("tags", tags);
        }
        return body;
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

    private JsonNode findRecord(JsonNode records, long orderId) {
        for (JsonNode row : records) {
            if (row.path("orderId").asLong() == orderId) {
                return row;
            }
        }
        return null;
    }

    // ------------------------------------------------------ 小程序评价接口

    @Test
    void customerCanReviewCompletedOrder() throws Exception {
        String token = customerToken(1);
        DeliveryWave wave = createWave(VEHICLE_ID, DRIVER_ID);
        Order order = createOrder(1L, "COMPLETED", wave.getId());

        JsonNode before = getData(token, "/api/mobile/orders/" + order.getId());
        assertThat(before.path("review").isNull() || before.path("review").isMissingNode()).isTrue();

        postReview(token, order.getId(), reviewBody(5, "很准时", "准时,态度好"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderId").value(order.getId()))
                .andExpect(jsonPath("$.data.customerId").value(1))
                .andExpect(jsonPath("$.data.vehicleId").value(VEHICLE_ID))
                .andExpect(jsonPath("$.data.driverId").value(DRIVER_ID))
                .andExpect(jsonPath("$.data.rating").value(5))
                .andExpect(jsonPath("$.data.content").value("很准时"))
                .andExpect(jsonPath("$.data.tags").value("准时,态度好"));

        DeliveryReview stored = reviewMapper.selectOne(new LambdaQueryWrapper<DeliveryReview>()
                .eq(DeliveryReview::getOrderId, order.getId()));
        assertThat(stored).isNotNull();
        assertThat(stored.getCustomerId()).isEqualTo(1L);
        assertThat(stored.getVehicleId()).isEqualTo(VEHICLE_ID);
        assertThat(stored.getDriverId()).isEqualTo(DRIVER_ID);
        assertThat(stored.getRating()).isEqualTo(5);
        assertThat(stored.getContent()).isEqualTo("很准时");
        assertThat(stored.getTags()).isEqualTo("准时,态度好");
        assertThat(stored.getCreatedAt()).isNotNull();

        JsonNode after = getData(token, "/api/mobile/orders/" + order.getId());
        assertThat(after.path("review").path("rating").asInt()).isEqualTo(5);
        assertThat(after.path("review").path("content").asText()).isEqualTo("很准时");
        assertThat(after.path("review").path("tags").asText()).isEqualTo("准时,态度好");
    }

    @Test
    void reviewingNonCompletedOrderReturns409() throws Exception {
        String token = customerToken(1);
        DeliveryWave wave = createWave(VEHICLE_ID, DRIVER_ID);
        Order order = createOrder(1L, "DELIVERING", wave.getId());

        postReview(token, order.getId(), reviewBody(5, "很好", null))
                .andExpect(status().isConflict());
    }

    @Test
    void duplicateReviewReturns409() throws Exception {
        String token = customerToken(1);
        DeliveryWave wave = createWave(VEHICLE_ID, DRIVER_ID);
        Order order = createOrder(1L, "COMPLETED", wave.getId());

        postReview(token, order.getId(), reviewBody(4, "不错", null))
                .andExpect(status().isOk());
        postReview(token, order.getId(), reviewBody(5, "再评一次", null))
                .andExpect(status().isConflict());
    }

    @Test
    void reviewingOtherCustomersOrderReturns404() throws Exception {
        String token = customerToken(1);
        DeliveryWave wave = createWave(VEHICLE_ID, DRIVER_ID);
        Order other = createOrder(2L, "COMPLETED", wave.getId());

        postReview(token, other.getId(), reviewBody(5, "很好", null))
                .andExpect(status().isNotFound());
    }

    @Test
    void ratingOutsideRangeReturns400() throws Exception {
        String token = customerToken(1);
        Order order = createOrder(1L, "COMPLETED", null);

        postReview(token, order.getId(), reviewBody(6, "很好", null))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingRatingReturns400() throws Exception {
        String token = customerToken(1);
        Order order = createOrder(1L, "COMPLETED", null);

        postReview(token, order.getId(), reviewBody(null, "很好", null))
                .andExpect(status().isBadRequest());
    }

    @Test
    void contentTooLongReturns400() throws Exception {
        String token = customerToken(1);
        Order order = createOrder(1L, "COMPLETED", null);

        postReview(token, order.getId(), reviewBody(5, "好".repeat(501), null))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminCannotPostMobileReview() throws Exception {
        String token = adminToken();
        Order order = createOrder(1L, "COMPLETED", null);

        postReview(token, order.getId(), reviewBody(5, "很好", null))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------ 管理端评价接口

    @Test
    void adminCanListReviewsWithDetails() throws Exception {
        String customerToken = customerToken(1);
        DeliveryWave wave = createWave(VEHICLE_ID, DRIVER_ID);
        Order order = createOrder(1L, "COMPLETED", wave.getId());
        postReview(customerToken, order.getId(), reviewBody(5, "很准时", "准时,态度好"))
                .andExpect(status().isOk());

        JsonNode data = getData(adminToken(), "/api/admin/reviews", "page", "1", "size", "50");
        assertThat(data.path("total").asLong()).isGreaterThanOrEqualTo(1);
        JsonNode row = findRecord(data.path("records"), order.getId());
        assertThat(row).isNotNull();

        Customer customer = customerMapper.selectById(1L);
        Vehicle vehicle = vehicleMapper.selectById(VEHICLE_ID);
        Employee driver = employeeMapper.selectById(DRIVER_ID);
        assertThat(row.path("orderNo").asText()).isEqualTo(order.getOrderNo());
        assertThat(row.path("customerId").asLong()).isEqualTo(1L);
        assertThat(row.path("customerName").asText()).isEqualTo(customer.getName());
        assertThat(row.path("vehicleId").asLong()).isEqualTo(VEHICLE_ID);
        assertThat(row.path("plateNumber").asText()).isEqualTo(vehicle.getPlateNumber());
        assertThat(row.path("driverId").asLong()).isEqualTo(DRIVER_ID);
        assertThat(row.path("driverName").asText()).isEqualTo(driver.getName());
        assertThat(row.path("rating").asInt()).isEqualTo(5);
        assertThat(row.path("content").asText()).isEqualTo("很准时");
        assertThat(row.path("tags").asText()).isEqualTo("准时,态度好");
        assertThat(row.path("createdAt").asText()).isNotBlank();
    }

    @Test
    void adminListFiltersByVehicle() throws Exception {
        String token = customerToken(1);
        Order orderA = createOrder(1L, "COMPLETED", createWave(VEHICLE_ID, DRIVER_ID).getId());
        Order orderB = createOrder(1L, "COMPLETED", createWave(3L, DRIVER_ID).getId());
        postReview(token, orderA.getId(), reviewBody(5, "A", null)).andExpect(status().isOk());
        postReview(token, orderB.getId(), reviewBody(4, "B", null)).andExpect(status().isOk());

        JsonNode data = getData(adminToken(), "/api/admin/reviews",
                "vehicleId", String.valueOf(VEHICLE_ID), "page", "1", "size", "50");
        assertThat(findRecord(data.path("records"), orderA.getId())).isNotNull();
        assertThat(findRecord(data.path("records"), orderB.getId())).isNull();
    }

    @Test
    void adminListFiltersByRating() throws Exception {
        String token = customerToken(1);
        Order orderA = createOrder(1L, "COMPLETED", null);
        Order orderB = createOrder(1L, "COMPLETED", null);
        postReview(token, orderA.getId(), reviewBody(5, "A", null)).andExpect(status().isOk());
        postReview(token, orderB.getId(), reviewBody(2, "B", null)).andExpect(status().isOk());

        JsonNode data = getData(adminToken(), "/api/admin/reviews",
                "rating", "2", "page", "1", "size", "50");
        assertThat(findRecord(data.path("records"), orderB.getId())).isNotNull();
        assertThat(findRecord(data.path("records"), orderA.getId())).isNull();
    }

    @Test
    void adminListFiltersByCreatedDateRange() throws Exception {
        String token = customerToken(1);
        Order order = createOrder(1L, "COMPLETED", null);
        postReview(token, order.getId(), reviewBody(5, "A", null)).andExpect(status().isOk());

        LocalDate today = LocalDate.now();
        JsonNode todayData = getData(adminToken(), "/api/admin/reviews",
                "startDate", today.toString(), "endDate", today.toString(),
                "page", "1", "size", "50");
        assertThat(findRecord(todayData.path("records"), order.getId())).isNotNull();

        LocalDate tomorrow = today.plusDays(1);
        JsonNode tomorrowData = getData(adminToken(), "/api/admin/reviews",
                "startDate", tomorrow.toString(), "endDate", tomorrow.toString(),
                "page", "1", "size", "50");
        assertThat(tomorrowData.path("records").size()).isZero();
    }

    @Test
    void summaryComputesAverageAndDistribution() throws Exception {
        String token = customerToken(1);
        for (int rating : new int[]{5, 4, 4}) {
            Order order = createOrder(1L, "COMPLETED", createWave(VEHICLE_ID, DRIVER_ID).getId());
            postReview(token, order.getId(), reviewBody(rating, "评价", null))
                    .andExpect(status().isOk());
        }

        JsonNode data = getData(adminToken(), "/api/admin/reviews/summary",
                "vehicleId", String.valueOf(VEHICLE_ID));
        assertThat(data.path("vehicleId").asLong()).isEqualTo(VEHICLE_ID);
        assertThat(data.path("totalCount").asLong()).isEqualTo(3L);
        assertThat(data.path("averageRating").decimalValue()).isEqualByComparingTo("4.33");
        assertThat(data.path("distribution").path("5").asLong()).isEqualTo(1L);
        assertThat(data.path("distribution").path("4").asLong()).isEqualTo(2L);
        assertThat(data.path("distribution").path("3").asLong()).isZero();
        assertThat(data.path("distribution").path("2").asLong()).isZero();
        assertThat(data.path("distribution").path("1").asLong()).isZero();
    }

    @Test
    void summaryWithoutVehicleCoversAllReviews() throws Exception {
        String token = customerToken(1);
        Order orderA = createOrder(1L, "COMPLETED", createWave(VEHICLE_ID, DRIVER_ID).getId());
        Order orderB = createOrder(1L, "COMPLETED", createWave(3L, DRIVER_ID).getId());
        postReview(token, orderA.getId(), reviewBody(5, "A", null)).andExpect(status().isOk());
        postReview(token, orderB.getId(), reviewBody(2, "B", null)).andExpect(status().isOk());

        JsonNode data = getData(adminToken(), "/api/admin/reviews/summary");
        assertThat(data.path("totalCount").asLong()).isEqualTo(2L);
        assertThat(data.path("averageRating").decimalValue()).isEqualByComparingTo("3.50");
        assertThat(data.path("distribution").path("5").asLong()).isEqualTo(1L);
        assertThat(data.path("distribution").path("2").asLong()).isEqualTo(1L);
    }

    @Test
    void summaryForVehicleWithoutReviewsReturnsZeros() throws Exception {
        JsonNode data = getData(adminToken(), "/api/admin/reviews/summary", "vehicleId", "1");
        assertThat(data.path("totalCount").asLong()).isZero();
        assertThat(data.path("averageRating").decimalValue()).isEqualByComparingTo("0");
        for (int star = 1; star <= 5; star++) {
            assertThat(data.path("distribution").path(String.valueOf(star)).asLong()).isZero();
        }
    }

    @Test
    void dispatcherCanAccessAdminReviews() throws Exception {
        mvc.perform(get("/api/admin/reviews")
                        .header("Authorization", "Bearer " + dispatcherToken()))
                .andExpect(status().isOk());
    }

    @Test
    void customerCannotAccessAdminReviews() throws Exception {
        mvc.perform(get("/api/admin/reviews")
                        .header("Authorization", "Bearer " + customerToken(1)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotAccessReviewSummaryWithoutAdminRole() throws Exception {
        mvc.perform(get("/api/admin/reviews/summary")
                        .header("Authorization", "Bearer " + customerToken(1)))
                .andExpect(status().isForbidden());
    }
}
