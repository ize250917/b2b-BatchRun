package com.dineflow;

import com.dineflow.customer.entity.CustomerPrice;
import com.dineflow.customer.mapper.CustomerPriceMapper;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MobileCartTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ProductMapper productMapper;
    @Autowired CustomerPriceMapper customerPriceMapper;

    private Product product;
    private Product second;

    @BeforeEach
    void setUp() {
        product = insertProduct("购物车测试商品A", new BigDecimal("10.00"));
        second = insertProduct("购物车测试商品B", new BigDecimal("20.00"));

        CustomerPrice price = new CustomerPrice();
        price.setCustomerId(1L);
        price.setProductId(product.getId());
        price.setPrice(new BigDecimal("8.00"));
        price.setCreatedAt(LocalDateTime.now());
        customerPriceMapper.insert(price);
    }

    private Product insertProduct(String name, BigDecimal basePrice) {
        Product p = new Product();
        p.setCategoryId(1L);
        p.setName(name);
        p.setBarcode("CART-" + name);
        p.setUnit("箱");
        p.setSpec("测试规格");
        p.setConversionRate(1);
        p.setMinOrderQty(1);
        p.setStepQty(1);
        p.setBoxWeightKg(new BigDecimal("2.50"));
        p.setBoxVolumeM3(new BigDecimal("0.100"));
        p.setEquivalentFactor(new BigDecimal("3"));
        p.setBasePrice(basePrice);
        p.setStock(50);
        p.setWarningThreshold(0);
        p.setStatus("ON_SALE");
        p.setCreatedAt(LocalDateTime.now());
        productMapper.insert(p);
        return p;
    }

    private String customerToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");
    }

    private String otherToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "13800000002", "123456", "CUSTOMER");
    }

    private JsonNode add(String token, long productId, int quantity) throws Exception {
        String response = mvc.perform(post("/api/mobile/cart/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId + ",\"quantity\":" + quantity + "}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    private JsonNode cart(String token) throws Exception {
        String response = mvc.perform(get("/api/mobile/cart")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    @Test
    void addAndMergeDuplicateProduct() throws Exception {
        String token = customerToken();
        add(token, product.getId(), 2);
        add(token, product.getId(), 3);

        JsonNode data = cart(token);
        assertThat(data.size()).isEqualTo(1);
        assertThat(data.get(0).path("quantity").asInt()).isEqualTo(5);
        assertThat(data.get(0).path("price").decimalValue()).isEqualByComparingTo("8.00");
        assertThat(data.get(0).path("amount").decimalValue()).isEqualByComparingTo("40.00");
        assertThat(data.get(0).path("invalid").asBoolean()).isFalse();
    }

    @Test
    void updateQuantityAndChecked() throws Exception {
        String token = customerToken();
        long itemId = add(token, product.getId(), 2).path("id").asLong();

        mvc.perform(put("/api/mobile/cart/items/" + itemId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4,\"checked\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(4))
                .andExpect(jsonPath("$.data.checked").value(false));
    }

    @Test
    void deleteCartItem() throws Exception {
        String token = customerToken();
        long itemId = add(token, product.getId(), 2).path("id").asLong();

        mvc.perform(delete("/api/mobile/cart/items/" + itemId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertThat(cart(token).size()).isZero();
    }

    @Test
    void clearOnlyCheckedItems() throws Exception {
        String token = customerToken();
        add(token, product.getId(), 1);
        long uncheckedId = add(token, second.getId(), 1).path("id").asLong();
        mvc.perform(put("/api/mobile/cart/items/" + uncheckedId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"checked\":false}"))
                .andExpect(status().isOk());

        mvc.perform(delete("/api/mobile/cart")
                        .header("Authorization", "Bearer " + token)
                        .param("checkedOnly", "true"))
                .andExpect(status().isOk());

        JsonNode data = cart(token);
        assertThat(data.size()).isEqualTo(1);
        assertThat(data.get(0).path("productId").asLong()).isEqualTo(second.getId());
    }

    @Test
    void cannotModifyAnotherCustomersCartItem() throws Exception {
        String token = customerToken();
        long itemId = add(token, product.getId(), 2).path("id").asLong();
        String other = otherToken();

        mvc.perform(put("/api/mobile/cart/items/" + itemId)
                        .header("Authorization", "Bearer " + other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/mobile/cart/items/" + itemId)
                        .header("Authorization", "Bearer " + other))
                .andExpect(status().isNotFound());
    }

    @Test
    void marksOffSaleProductInvalid() throws Exception {
        String token = customerToken();
        add(token, product.getId(), 2);
        product.setStatus("OFF_SALE");
        productMapper.updateById(product);

        JsonNode data = cart(token);
        assertThat(data.get(0).path("invalid").asBoolean()).isTrue();
        assertThat(data.get(0).path("invalidReason").asText()).isEqualTo("商品已下架");
    }

    @Test
    void marksInsufficientStockInvalid() throws Exception {
        String token = customerToken();
        add(token, product.getId(), 5);
        product.setStock(2);
        productMapper.updateById(product);

        JsonNode data = cart(token);
        assertThat(data.get(0).path("invalid").asBoolean()).isTrue();
        assertThat(data.get(0).path("invalidReason").asText()).isEqualTo("库存不足");
    }

    @Test
    void rejectsZeroQuantity() throws Exception {
        String token = customerToken();

        mvc.perform(post("/api/mobile/cart/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + product.getId() + ",\"quantity\":0}"))
                .andExpect(status().isBadRequest());
    }
}
