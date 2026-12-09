package com.dineflow.order.dto;

/**
 * 小程序异常改派请求。
 *
 * @param reason 改派原因，必填
 */
public record MobileReassignRequest(String reason) {
}
