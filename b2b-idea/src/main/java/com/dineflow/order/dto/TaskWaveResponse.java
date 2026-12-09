package com.dineflow.order.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 管理端订单关联的批次 / 车辆信息。
 *
 * @param waveNo      批次号
 * @param status      批次状态
 * @param plateNumber 车牌
 * @param driverName  司机姓名
 */
public record TaskWaveResponse(
        Long id,
        String waveNo,
        String status,
        LocalDate deliveryDate,
        Long vehicleId,
        String plateNumber,
        Long driverId,
        String driverName,
        Integer orderCount,
        BigDecimal loadingRate,
        LocalDateTime createdAt) {
}
