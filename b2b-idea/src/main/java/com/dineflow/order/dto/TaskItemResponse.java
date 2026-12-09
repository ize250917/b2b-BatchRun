package com.dineflow.order.dto;

import java.math.BigDecimal;

/**
 * 管理端订单明细行。
 *
 * @param productName     商品名称
 * @param unitPrice       成交单价
 * @param quantity        数量
 * @param amount          明细金额
 * @param equivalentTotal 当量小计
 */
public record TaskItemResponse(
        Long id,
        Long productId,
        String productName,
        BigDecimal unitPrice,
        String spec,
        Integer quantity,
        BigDecimal amount,
        BigDecimal boxWeightKg,
        BigDecimal boxVolumeM3,
        BigDecimal equivalentFactor,
        BigDecimal equivalentTotal) {
}
