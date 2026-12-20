/**
 * 文件：TaskReviewResponse.java
 * 模块：order（订单模块）
 * 作用：订单详情中的评价信息，订单未评价时为 null。
 * 主要内容：
 *   - 评价 ID、评分、文字内容、标签、评价时间。
 * 依赖：无。
 * 被谁使用：TaskDetailResponse、OrderQueryService。
 */
package com.dineflow.order.dto;

import java.time.LocalDateTime;

/**
 * 订单详情里的评价摘要。
 *
 * @param id        评价 ID
 * @param rating    评分 1–5
 * @param content   文字评价
 * @param tags      评价标签，逗号分隔
 * @param createdAt 评价时间
 */
public record TaskReviewResponse(
        Long id,
        Integer rating,
        String content,
        String tags,
        LocalDateTime createdAt) {
}
