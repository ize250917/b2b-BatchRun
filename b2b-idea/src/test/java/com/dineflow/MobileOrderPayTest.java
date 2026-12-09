package com.dineflow;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.order.entity.CartItem;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.CartItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.payment.entity.PaymentRecord;
import com.dineflow.payment.mapper.PaymentRecordMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MobileOrderPayTest {

    private static final long CUSTOMER_ID = 1L;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ProductMapper productMapper;
    @Autowired CartItemMapper cartItemMapper;
    @Autowired OrderMapper orderMapper;
    @Autowired PaymentRecordMapper paymentRecordMapper;

    private Product product;

    @BeforeEach
    void setUp() {
        product = new Product();
        product.setCategoryId(1L);
        product.setName("支付测试商品");
        product.setBarcode("PAY-TEST");
        product.setUnit("箱");
        product.setSpec("测试规格");
        product.setConversionRate(1);
        product.setMinOrderQty(1);
        product.setStepQty(1);
        product.setBoxWeightKg(new BigDecimal("2.50"));
        product.setBoxVolumeM3(new BigDecimal("0.100"));
        product.setEquivalentFactor(new BigDecimal("3"));
        product.setBasePrice(new BigDecimal("10.00"));
        product.setStock(100);
        product.setWarningThreshold(0);
        product.setStatus("ON_SALE");
        product.setCreatedAt(LocalDateTime.now());
        productMapper.insert(product);

        CartItem cart = new CartItem();
        cart.setCustomerId(CUSTOMER_ID);
        cart.setProductId(product.getId());
        cart.setQuantity(2);
        cart.setChecked(true);
        cart.setCreatedAt(LocalDateTime.now());
        cartItemMapper.insert(cart);
    }

    private String customerToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");
    }

    private JsonNode createOrder(String token) throws Exception {
        String response = mvc.perform(post("/api/mobile/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":1}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    private JsonNode pay(String token, long orderId) throws Exception {
        String response = mvc.perform(post("/api/mobile/orders/" + orderId + "/pay")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    @Test
    void customerCanPayOwnOrder() throws Exception {
        String token = customerToken();
        JsonNode order = createOrder(token);
        long orderId = order.path("id").asLong();

        mvc.perform(post("/api/mobile/orders/" + orderId + "/pay")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payStatus").value("PAID"))
                .andExpect(jsonPath("$.data.orderStatus").value("PENDING_ASSIGN"))
                .andExpect(jsonPath("$.data.paymentNo").value(startsWith("PAY")));

        assertThat(productMapper.selectById(product.getId()).getStock()).isEqualTo(98);
        assertThat(paymentRecordMapper.selectCount(new LambdaQueryWrapper<PaymentRecord>()
                .eq(PaymentRecord::getOrderId, orderId))).isEqualTo(1);

        Order stored = orderMapper.selectById(orderId);
        assertThat(stored.getStatus()).isEqualTo("PENDING_ASSIGN");
        assertThat(stored.getPayStatus()).isEqualTo("PAID");
    }

    @Test
    void payingTwiceIsIdempotent() throws Exception {
        String token = customerToken();
        long orderId = createOrder(token).path("id").asLong();

        String firstPaymentNo = pay(token, orderId).path("paymentNo").asText();
        String secondPaymentNo = pay(token, orderId).path("paymentNo").asText();

        assertThat(secondPaymentNo).isEqualTo(firstPaymentNo);
        assertThat(productMapper.selectById(product.getId()).getStock()).isEqualTo(98);
        assertThat(paymentRecordMapper.selectCount(new LambdaQueryWrapper<PaymentRecord>()
                .eq(PaymentRecord::getOrderId, orderId))).isEqualTo(1);
    }

    @Test
    void cannotPayAnotherCustomersOrder() throws Exception {
        String token = customerToken();
        long orderId = createOrder(token).path("id").asLong();
        String otherToken = TestAuthSupport.login(mvc, json, "13800000002", "123456", "CUSTOMER");

        mvc.perform(post("/api/mobile/orders/" + orderId + "/pay")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("订单不存在"));

        assertThat(productMapper.selectById(product.getId()).getStock()).isEqualTo(100);
    }

    @Test
    void rejectsPayingCanceledOrder() throws Exception {
        String token = customerToken();
        long orderId = createOrder(token).path("id").asLong();
        Order stored = orderMapper.selectById(orderId);
        stored.setStatus("CANCELED");
        orderMapper.updateById(stored);

        mvc.perform(post("/api/mobile/orders/" + orderId + "/pay")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("订单状态不允许支付"));
    }

    @Test
    void insufficientStockLeavesOrderUnpaid() throws Exception {
        String token = customerToken();
        long orderId = createOrder(token).path("id").asLong();
        product.setStock(1);
        productMapper.updateById(product);

        mvc.perform(post("/api/mobile/orders/" + orderId + "/pay")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("库存不足"));

        Order stored = orderMapper.selectById(orderId);
        assertThat(stored.getStatus()).isEqualTo("PENDING_PAYMENT");
        assertThat(stored.getPayStatus()).isEqualTo("UNPAID");
        assertThat(productMapper.selectById(product.getId()).getStock()).isEqualTo(1);
    }
}
