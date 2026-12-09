package com.dineflow.customer.dto;

import com.dineflow.order.entity.Order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Compact order row used by the customer detail drawer; deliberately independent from the
 * order module response so Task 10 can evolve separately.
 */
public record CustomerRecentOrder(String orderNo, BigDecimal amount, String status,
                                  LocalDateTime createdAt) {

    public static CustomerRecentOrder from(Order order) {
        return new CustomerRecentOrder(order.getOrderNo(), order.getTotalAmount(),
                order.getStatus(), order.getCreatedAt());
    }
}
