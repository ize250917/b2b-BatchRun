/**
 * 文件：ProductResponse.java
 * 模块：product（商品/库存管理）
 * 作用：商品的响应视图，在商品字段基础上附带冗余的分类名称，便于列表展示。
 * 主要内容：
 *   - from：由 Product 实体与分类名构造视图。
 * 依赖：Product。
 * 被谁使用：ProductService、ProductController、ProductStockController。
 */
package com.dineflow.product.dto;

import com.dineflow.product.entity.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Product view including the denormalized category name for list display.
 */
public record ProductResponse(Long id, Long categoryId, String categoryName, String name,
                              String barcode, String imageUrl, String unit, String spec,
                              Integer conversionRate, Integer minOrderQty, Integer stepQty,
                              BigDecimal boxWeightKg, BigDecimal boxVolumeM3, BigDecimal basePrice,
                              Integer stock, Integer warningThreshold, String status,
                              LocalDateTime createdAt, BigDecimal equivalentFactor) {

    /**
     * 由商品实体与分类名构造响应视图。
     *
     * @param product      商品实体
     * @param categoryName 分类名称，可为 null
     * @return 商品响应视图
     */
    public static ProductResponse from(Product product, String categoryName) {
        return new ProductResponse(product.getId(), product.getCategoryId(), categoryName,
                product.getName(), product.getBarcode(), product.getImageUrl(), product.getUnit(),
                product.getSpec(), product.getConversionRate(), product.getMinOrderQty(),
                product.getStepQty(), product.getBoxWeightKg(), product.getBoxVolumeM3(),
                product.getBasePrice(), product.getStock(), product.getWarningThreshold(),
                product.getStatus(), product.getCreatedAt(), product.getEquivalentFactor());
    }
}
