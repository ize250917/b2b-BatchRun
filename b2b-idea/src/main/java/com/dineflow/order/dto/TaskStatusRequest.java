package com.dineflow.order.dto;

/**
 * 管理端订单状态流转请求。
 *
 * <p>toStatus 取值见 OrderStatus；reason 在异常 / 取消 / 改派时必填。</p>
 */
public record TaskStatusRequest(String toStatus, String reason) {
}
