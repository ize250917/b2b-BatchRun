package com.dineflow.order.dto;

import java.time.LocalDateTime;

/**
 * 管理端订单状态时间轴行。
 *
 * @param fromStatus   原状态
 * @param toStatus     新状态
 * @param operatorName 操作人姓名
 * @param remark       备注 / 原因
 * @param createdAt    操作时间
 */
public record TaskStatusLogResponse(
        Long id,
        String fromStatus,
        String toStatus,
        Long operatorId,
        String operatorName,
        String remark,
        LocalDateTime createdAt) {
}
