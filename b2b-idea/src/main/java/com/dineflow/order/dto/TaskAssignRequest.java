package com.dineflow.order.dto;

/**
 * 管理端手工分车请求。
 *
 * <p>vehicleId 必填；driverId 不传时使用车辆的默认司机。</p>
 */
public record TaskAssignRequest(Long vehicleId, Long driverId) {
}
