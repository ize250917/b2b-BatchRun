package com.dineflow.customer.dto;

import com.dineflow.customer.entity.CustomerAddress;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AddressResponse(Long id, Long customerId, String name, String detailAddress,
                              String contactName, String phone, Long regionId, String regionName,
                              BigDecimal longitude, BigDecimal latitude, Boolean isDefault,
                              LocalDateTime createdAt) {

    public static AddressResponse from(CustomerAddress address, String regionName) {
        return new AddressResponse(address.getId(), address.getCustomerId(), address.getName(),
                address.getDetailAddress(), address.getContactName(), address.getPhone(),
                address.getRegionId(), regionName, address.getLongitude(), address.getLatitude(),
                address.getIsDefault(), address.getCreatedAt());
    }
}
