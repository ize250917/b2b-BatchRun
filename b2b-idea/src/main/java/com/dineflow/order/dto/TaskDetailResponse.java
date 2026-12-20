package com.dineflow.order.dto;

import java.util.List;

/**
 * 管理端订单详情。
 *
 * @param task       订单基础信息
 * @param items      订单明细
 * @param statusLogs 状态时间轴
 * @param wave       批次 / 车辆
 * @param review     评价信息，未评价时为 null
 */
public record TaskDetailResponse(
        TaskResponse task,
        List<TaskItemResponse> items,
        List<TaskStatusLogResponse> statusLogs,
        TaskWaveResponse wave,
        TaskReviewResponse review) {
}
