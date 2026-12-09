/**
 * 文件：StockLogResponse.java
 * 模块：product（商品/库存管理）
 * 作用：库存流水的响应视图，在流水字段基础上附带商品名与操作人姓名，便于管理端展示。
 * 主要内容：
 *   - from：由 StockLog 实体、商品名与操作人姓名构造视图。
 * 依赖：StockLog。
 * 被谁使用：StockService、StockLogController。
 */
package com.dineflow.product.dto;

import com.dineflow.product.entity.StockLog;

import java.time.LocalDateTime;

/**
 * Stock movement row enriched with product and operator display names for the admin list.
 */
public record StockLogResponse(Long id, Long productId, String productName,
                               Integer beforeStock, Integer afterStock, Integer delta,
                               String type, String reason, String relatedNo,
                               Long operatorId, String operatorName,
                               LocalDateTime createdAt) {

    /**
     * 由库存流水实体与商品名、操作人姓名构造响应视图。
     *
     * @param log          库存流水实体
     * @param productName  商品名称，可为 null
     * @param operatorName 操作人姓名，可为 null
     * @return 库存流水响应视图
     */
    public static StockLogResponse from(StockLog log, String productName, String operatorName) {
        return new StockLogResponse(log.getId(), log.getProductId(), productName,
                log.getBeforeStock(), log.getAfterStock(), log.getDelta(), log.getType(),
                log.getReason(), log.getRelatedNo(), log.getOperatorId(), operatorName,
                log.getCreatedAt());
    }
}
