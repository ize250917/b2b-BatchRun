package com.dineflow.order.dto;

import java.time.LocalDateTime;

/**
 * 小程序提交订单请求。购物车勾选项由服务端读取，不在请求里传商品明细。
 */
public record MobileOrderCreateRequest(
        Long addressId,
        LocalDateTime appointmentStart,
        LocalDateTime appointmentEnd,
        String remark) {
}
