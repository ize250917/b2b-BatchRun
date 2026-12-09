package com.dineflow.order.dto;

import com.dineflow.order.entity.Order;
import com.dineflow.order.entity.OrderItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 小程序提交订单后的订单详情响应。
 */
public record MobileOrderDetailResponse(
        Long id,
        String orderNo,
        String status,
        String payStatus,
        LocalDate deliveryDate,
        BigDecimal totalAmount,
        BigDecimal equivalentTotal,
        LocalDateTime appointmentStart,
        LocalDateTime appointmentEnd,
        List<MobileOrderItemResponse> items) {

    public static MobileOrderDetailResponse from(Order order, List<OrderItem> items) {
        return new MobileOrderDetailResponse(
                order.getId(),
                order.getOrderNo(),
                order.getStatus(),
                order.getPayStatus(),
                order.getDeliveryDate(),
                order.getTotalAmount(),
                order.getEquivalentTotal(),
                order.getAppointmentStart(),
                order.getAppointmentEnd(),
                items.stream().map(MobileOrderItemResponse::from).toList());
    }
}
