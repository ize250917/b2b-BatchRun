package com.dineflow.customer.dto;

import java.math.BigDecimal;

/**
 * Single customer-price upsert. {@code reason} is mandatory because every price change is
 * written to the audit trail.
 */
public record PriceRequest(Long productId, BigDecimal price, String reason) {
}
