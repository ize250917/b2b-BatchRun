package com.dineflow;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.order.entity.CartItem;
import com.dineflow.order.mapper.CartItemMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.mapper.ProductMapper;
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
class MobileOrderCreateTest {

    private static final long CUSTOMER_ID = 1L;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ProductMapper productMapper;
    @Autowired CartItemMapper cartItemMapper;

    private Product product;

    @BeforeEach
    void setUp() {
        product = new Product();
        product.setCategoryId(1L);
        product.setName("当量测试商品");
        product.setBarcode("EQ-TEST");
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

    private String orderBody(long addressId) {
        return """
                {"addressId": %d}
                """.formatted(addressId);
    }

    @Test
    void customerCanSubmitOrderFromCheckedCart() throws Exception {
        String token = customerToken();

        mvc.perform(post("/api/mobile/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.data.payStatus").value("UNPAID"))
                .andExpect(jsonPath("$.data.orderNo").value(startsWith("DF")))
                .andExpect(jsonPath("$.data.totalAmount").value(20.00))
                .andExpect(jsonPath("$.data.equivalentTotal").value(6.00))
                .andExpect(jsonPath("$.data.items[0].quantity").value(2))
                .andExpect(jsonPath("$.data.items[0].equivalentTotal").value(6.00));
    }

    @Test
    void submittingOrderClearsCheckedCartItems() throws Exception {
        String token = customerToken();

        mvc.perform(post("/api/mobile/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(1L)))
                .andExpect(status().isOk());

        long remaining = cartItemMapper.selectCount(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getCustomerId, CUSTOMER_ID));
        assertThat(remaining).isZero();
    }

    @Test
    void rejectsEmptyCheckedCart() throws Exception {
        cartItemMapper.delete(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getCustomerId, CUSTOMER_ID));
        String token = customerToken();

        mvc.perform(post("/api/mobile/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(1L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请先勾选要下单的商品"));
    }

    @Test
    void rejectsAddressNotOwnedByCustomer() throws Exception {
        String token = customerToken();

        mvc.perform(post("/api/mobile/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(2L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("地址不属于当前商户"));
    }

    @Test
    void rejectsOffSaleProduct() throws Exception {
        product.setStatus("OFF_SALE");
        productMapper.updateById(product);
        String token = customerToken();

        mvc.perform(post("/api/mobile/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(1L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("商品已下架"));
    }

    @Test
    void rejectsInsufficientStock() throws Exception {
        product.setStock(1);
        productMapper.updateById(product);
        String token = customerToken();

        mvc.perform(post("/api/mobile/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(1L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("库存不足"));
    }
}
