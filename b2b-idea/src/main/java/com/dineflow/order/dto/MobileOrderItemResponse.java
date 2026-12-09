package com.dineflow.order.dto;

import com.dineflow.order.entity.OrderItem;

import java.math.BigDecimal;

/**
 * 小程序订单明细响应。
 */
public record MobileOrderItemResponse(
        Long productId,
        String productName,
        BigDecimal unitPrice,
        Integer quantity,
        BigDecimal amount,
        BigDecimal equivalentTotal) {

    public static MobileOrderItemResponse from(OrderItem item) {
        return new MobileOrderItemResponse(
                item.getProductId(),
                item.getProductNameSnapshot(),
                item.getUnitPriceSnapshot(),
                item.getQuantity(),
                item.getAmount(),
                item.getEquivalentTotal());
    }
}
