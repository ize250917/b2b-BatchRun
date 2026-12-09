/**
 * 文件：StockAdjustRequest.java
 * 模块：product（商品/库存管理）
 * 作用：手工库存调整的请求体，描述库存变动量与调整原因。
 * 主要内容：
 *   - delta：库存变动量；
 *   - reason：调整原因。
 * 依赖：无。
 * 被谁使用：ProductStockController、StockService。
 */
package com.dineflow.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Manual stock adjustment payload. {@code delta} may be negative; the resulting stock
 * must stay non-negative. {@code reason} is mandatory and lands in stock_log/audit_log.
 */
public record StockAdjustRequest(
        @NotNull(message = "调整数量不能为空") Integer delta,
        @NotBlank(message = "调整原因不能为空") String reason) {
}
