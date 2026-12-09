package com.dineflow.customer.dto;

import java.math.BigDecimal;

/**
 * Create/update payload for a customer address. Longitude and latitude are required:
 * the frontend mocks map positioning and always sends both.
 */
public record AddressRequest(Long id, String name, String detailAddress, String contactName,
                             String phone, Long regionId, BigDecimal longitude,
                             BigDecimal latitude, Boolean isDefault) {
}
