package com.dineflow;

import com.dineflow.customer.entity.CustomerPrice;
import com.dineflow.customer.mapper.CustomerPriceMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.entity.ProductCategory;
import com.dineflow.product.mapper.ProductCategoryMapper;
import com.dineflow.product.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MobileCatalogTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ProductMapper productMapper;
    @Autowired ProductCategoryMapper categoryMapper;
    @Autowired CustomerPriceMapper customerPriceMapper;

    private Product product;

    @BeforeEach
    void setUp() {
        product = insertProduct("移动端测试商品", new BigDecimal("10.00"), new BigDecimal("3"));
        CustomerPrice price = new CustomerPrice();
        price.setCustomerId(1L);
        price.setProductId(product.getId());
        price.setPrice(new BigDecimal("8.00"));
        price.setCreatedAt(LocalDateTime.now());
        customerPriceMapper.insert(price);
    }

    private Product insertProduct(String name, BigDecimal basePrice, BigDecimal factor) {
        Product p = new Product();
        p.setCategoryId(1L);
        p.setName(name);
        p.setBarcode("MOBILE-" + name);
        p.setUnit("箱");
        p.setSpec("测试规格");
        p.setConversionRate(1);
        p.setMinOrderQty(1);
        p.setStepQty(1);
        p.setBoxWeightKg(new BigDecimal("2.50"));
        p.setBoxVolumeM3(new BigDecimal("0.100"));
        p.setEquivalentFactor(factor);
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

    @Test
    void productListUsesCustomersOwnPrice() throws Exception {
        String token = customerToken();

        mvc.perform(get("/api/mobile/products")
                        .header("Authorization", "Bearer " + token)
                        .param("keyword", "移动端测试商品")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].price").value(8.00))
                .andExpect(jsonPath("$.data.records[0].equivalentFactor").value(3))
                .andExpect(jsonPath("$.data.records[0].status").value("ON_SALE"));
    }

    @Test
    void productDetailUsesCustomersOwnPrice() throws Exception {
        String token = customerToken();

        mvc.perform(get("/api/mobile/products/" + product.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").value(8.00))
                .andExpect(jsonPath("$.data.equivalentFactor").value(3));
    }

    @Test
    void productWithoutCustomerPriceFallsBackToBasePrice() throws Exception {
        Product other = insertProduct("无专属价商品", new BigDecimal("12.50"), new BigDecimal("1"));
        String token = customerToken();

        mvc.perform(get("/api/mobile/products/" + other.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").value(12.50));
    }

    @Test
    void disabledCategoryIsHidden() throws Exception {
        ProductCategory disabled = new ProductCategory();
        disabled.setName("停用分类");
        disabled.setSort(99);
        disabled.setStatus("DISABLED");
        disabled.setCreatedAt(LocalDateTime.now());
        categoryMapper.insert(disabled);
        String token = customerToken();

        String response = mvc.perform(get("/api/mobile/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode data = json.readTree(response).path("data");
        assertThat(data.findValuesAsText("name")).doesNotContain("停用分类");
    }

    @Test
    void offSaleProductDetailReturns404() throws Exception {
        product.setStatus("OFF_SALE");
        productMapper.updateById(product);
        String token = customerToken();

        mvc.perform(get("/api/mobile/products/" + product.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
