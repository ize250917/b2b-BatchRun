package com.dineflow.mobile.dto;

/**
 * 修改购物车项请求：quantity / checked 传 null 表示不改。
 */
public record MobileCartUpdateRequest(Integer quantity, Boolean checked) {
}
