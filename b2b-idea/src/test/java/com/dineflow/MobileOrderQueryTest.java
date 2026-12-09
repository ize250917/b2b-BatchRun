package com.dineflow;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.enums.OriginType;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.order.entity.Order;
import com.dineflow.order.entity.OrderItem;
import com.dineflow.order.mapper.OrderItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MobileOrderQueryTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OrderMapper orderMapper;
    @Autowired OrderItemMapper orderItemMapper;
    @Autowired ProductMapper productMapper;

    private String customerToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");
    }

    private String otherToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "13800000002", "123456", "CUSTOMER");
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

    private Order createOrder(long customerId, String status) {
        Order order = new Order();
        order.setOrderNo("DFTEST" + System.nanoTime());
        order.setCustomerId(customerId);
        order.setAddressId(customerId);
        order.setAddressSnapshot("测试地址");
        order.setContactNameSnapshot("测试联系人");
        order.setContactPhoneSnapshot("13800000001");
        order.setRegionId(1L);
        order.setStatus(status);
        order.setPayStatus(status.equals("PENDING_PAYMENT")
                ? PayStatus.UNPAID.name() : PayStatus.PAID.name());
        order.setDeliveryDate(LocalDate.now().plusDays(1));
        order.setTotalAmount(new BigDecimal("20.00"));
        order.setTotalBoxes(2);
        order.setTotalWeightKg(new BigDecimal("5.00"));
        order.setTotalVolumeM3(new BigDecimal("0.200"));
        order.setEquivalentTotal(new BigDecimal("2.00"));
        order.setPushed(false);
        order.setOrigin(OriginType.CUSTOMER.name());
        order.setVersion(0);
        order.setCreatedAt(LocalDateTime.now());
        orderMapper.insert(order);
        return order;
    }

    private void addItem(Order order, int quantity) {
        Product product = productMapper.selectById(1L);
        OrderItem item = new OrderItem();
        item.setOrderId(order.getId());
        item.setProductId(product.getId());
        item.setProductNameSnapshot(product.getName());
        item.setUnitPriceSnapshot(product.getBasePrice());
        item.setSpecSnapshot(product.getSpec());
        item.setQuantity(quantity);
        item.setAmount(product.getBasePrice().multiply(BigDecimal.valueOf(quantity)));
        item.setBoxWeightKg(product.getBoxWeightKg());
        item.setBoxVolumeM3(product.getBoxVolumeM3());
        item.setEquivalentFactor(product.getEquivalentFactor());
        item.setEquivalentTotal(product.getEquivalentFactor()
                .multiply(BigDecimal.valueOf(quantity)));
        orderItemMapper.insert(item);
    }

    @Test
    void listsOnlyOwnOrders() throws Exception {
        String token = customerToken();
        createOrder(1L, "PENDING_PAYMENT");

        JsonNode data = data(token, "/api/mobile/orders", "page", "1", "size", "50");

        assertThat(data.path("records").size()).isGreaterThan(0);
        data.path("records").forEach(row ->
                assertThat(row.path("customerId").asLong()).isEqualTo(1L));
    }

    @Test
    void detailReturnsOwnOrder() throws Exception {
        String token = customerToken();
        Order order = createOrder(1L, "PENDING_PAYMENT");

        mvc.perform(get("/api/mobile/orders/" + order.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.orderNo").value(order.getOrderNo()))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.statusLogs").isArray());
    }

    @Test
    void detailOfOtherCustomerReturns404() throws Exception {
        String token = customerToken();
        Order other = createOrder(2L, "PENDING_PAYMENT");

        mvc.perform(get("/api/mobile/orders/" + other.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteUnpaidOrderCancelsItAndHidesItFromDefaultList() throws Exception {
        String token = customerToken();
        Order order = createOrder(1L, "PENDING_PAYMENT");

        mvc.perform(delete("/api/mobile/orders/" + order.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        Order stored = orderMapper.selectById(order.getId());
        assertThat(stored.getStatus()).isEqualTo("CANCELED");
        assertThat(stored.getPayStatus()).isEqualTo("UNPAID");

        JsonNode all = data(token, "/api/mobile/orders", "page", "1", "size", "50");
        assertThat(all.path("records").findValuesAsText("id"))
                .doesNotContain(String.valueOf(order.getId()));

        JsonNode canceled = data(token, "/api/mobile/orders",
                "status", "CANCELED", "page", "1", "size", "50");
        assertThat(canceled.path("records").findValuesAsText("id"))
                .contains(String.valueOf(order.getId()));
    }

    @Test
    void deletePaidOrderRestoresStock() throws Exception {
        String token = customerToken();
        Order order = createOrder(1L, "PENDING_ASSIGN");
        addItem(order, 2);
        int stockBefore = productMapper.selectById(1L).getStock();

        mvc.perform(delete("/api/mobile/orders/" + order.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        Order stored = orderMapper.selectById(order.getId());
        assertThat(stored.getStatus()).isEqualTo("CANCELED");
        assertThat(stored.getPayStatus()).isEqualTo("REFUNDED");
        assertThat(productMapper.selectById(1L).getStock()).isEqualTo(stockBefore + 2);
    }

    @Test
    void deleteOtherCustomerOrderReturns404() throws Exception {
        String token = customerToken();
        Order other = createOrder(2L, "PENDING_PAYMENT");

        mvc.perform(delete("/api/mobile/orders/" + other.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteDeliveringOrderIsRejected() throws Exception {
        String token = customerToken();
        Order order = createOrder(1L, "DELIVERING");

        mvc.perform(delete("/api/mobile/orders/" + order.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());
    }
}
