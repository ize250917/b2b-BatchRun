package com.dineflow.customer.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Customer profile plus addresses, customer-specific prices, the latest 30 orders and the
 * cumulative paid amount.
 */
public record CustomerDetailResponse(Long id, String name, String contactName, String phone,
                                     Long regionId, String regionName, String businessOpenTime,
                                     String businessCloseTime, String status, Boolean hasArrears,
                                     String remark, Boolean mustChangePassword,
                                     LocalDateTime createdAt, BigDecimal totalSpent,
                                     List<AddressResponse> addresses, List<PriceResponse> prices,
                                     List<CustomerRecentOrder> recentOrders) {

    public CustomerDetailResponse {
        addresses = addresses == null ? List.of() : List.copyOf(addresses);
        prices = prices == null ? List.of() : List.copyOf(prices);
        recentOrders = recentOrders == null ? List.of() : List.copyOf(recentOrders);
    }
}
