package com.dineflow.customer.dto;

import com.dineflow.customer.entity.CustomerPrice;
import com.dineflow.product.entity.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PriceResponse(Long id, Long customerId, Long productId, String productName,
                            BigDecimal basePrice, BigDecimal price, LocalDateTime createdAt) {

    public static PriceResponse from(CustomerPrice price, Product product) {
        return new PriceResponse(price.getId(), price.getCustomerId(), price.getProductId(),
                product == null ? null : product.getName(),
                product == null ? null : product.getBasePrice(),
                price.getPrice(), price.getCreatedAt());
    }
}
