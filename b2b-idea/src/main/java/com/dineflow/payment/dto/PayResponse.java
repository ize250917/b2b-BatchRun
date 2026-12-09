package com.dineflow.payment.dto;

/**
 * 模拟支付响应。
 */
public record PayResponse(
        Long orderId,
        String orderNo,
        String payStatus,
        String orderStatus,
        String paymentNo) {
}
