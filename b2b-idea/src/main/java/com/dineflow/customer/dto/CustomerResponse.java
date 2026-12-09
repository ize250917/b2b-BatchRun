package com.dineflow.customer.dto;

import com.dineflow.customer.entity.Customer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Customer list row. The password hash is never exposed.
 */
public record CustomerResponse(Long id, String name, String contactName, String phone,
                               Long regionId, String regionName, String businessOpenTime,
                               String businessCloseTime, String status, Boolean hasArrears,
                               String remark, Boolean mustChangePassword, LocalDateTime createdAt,
                               BigDecimal totalSpent) {

    public static CustomerResponse from(Customer customer, String regionName, BigDecimal totalSpent) {
        return new CustomerResponse(customer.getId(), customer.getName(), customer.getContactName(),
                customer.getPhone(), customer.getRegionId(), regionName, customer.getBusinessOpenTime(),
                customer.getBusinessCloseTime(), customer.getStatus(), customer.getHasArrears(),
                customer.getRemark(), customer.getMustChangePassword(), customer.getCreatedAt(),
                totalSpent == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : totalSpent);
    }
}
