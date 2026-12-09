package com.dineflow.mobile.dto;

import java.math.BigDecimal;

/**
 * 小程序购物车项视图。
 */
public record MobileCartItemResponse(
        Long id,
        Long productId,
        String productName,
        String imageUrl,
        String spec,
        BigDecimal price,
        Integer quantity,
        Boolean checked,
        Integer stock,
        Integer minOrderQty,
        Integer stepQty,
        BigDecimal amount,
        Boolean invalid,
        String invalidReason) {
}
