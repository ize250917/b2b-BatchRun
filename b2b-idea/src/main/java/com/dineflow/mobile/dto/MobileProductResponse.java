package com.dineflow.mobile.dto;

import com.dineflow.product.entity.Product;

import java.math.BigDecimal;

/**
 * 小程序商品视图：price 为当前商户的专属价（没有则为基础价）。
 */
public record MobileProductResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String name,
        String imageUrl,
        String unit,
        String spec,
        BigDecimal price,
        Integer stock,
        Integer minOrderQty,
        Integer stepQty,
        BigDecimal equivalentFactor,
        String status) {

    public static MobileProductResponse from(Product product, String categoryName,
                                             BigDecimal price) {
        return new MobileProductResponse(
                product.getId(),
                product.getCategoryId(),
                categoryName,
                product.getName(),
                product.getImageUrl(),
                product.getUnit(),
                product.getSpec(),
                price,
                product.getStock(),
                product.getMinOrderQty(),
                product.getStepQty(),
                product.getEquivalentFactor(),
                product.getStatus());
    }
}
