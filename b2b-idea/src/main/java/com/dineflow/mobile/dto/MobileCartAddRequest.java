package com.dineflow.mobile.dto;

/**
 * 加购物车请求。
 */
public record MobileCartAddRequest(Long productId, Integer quantity) {
}
