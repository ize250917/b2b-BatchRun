package com.dineflow.customer.dto;

import java.math.BigDecimal;

/**
 * Batch customer-price update. {@code PERCENT} scales every existing override by the given
 * percentage; {@code CATEGORY} resets the customer overrides of one category to the product
 * base price.
 */
public record PriceBatchRequest(String mode, BigDecimal percent, Long categoryId, String reason) {
}
