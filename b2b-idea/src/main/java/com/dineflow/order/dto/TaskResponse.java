package com.dineflow.order.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 管理端订单列表行 / 详情基础信息。
 *
 * @param orderNo         订单号
 * @param customerName    商户名称
 * @param contactName     联系人
 * @param contactPhone    联系电话
 * @param addressSnapshot 收货地址
 * @param status          订单状态
 * @param payStatus       支付状态
 * @param totalAmount     总金额
 * @param equivalentTotal 总当量
 * @param deliveryDate    配送日期
 * @param waveNo          批次号
 * @param plateNumber     车牌
 * @param createdAt       下单时间
 */
public record TaskResponse(
        Long id,
        String orderNo,
        Long customerId,
        String customerName,
        String contactName,
        String contactPhone,
        String addressSnapshot,
        Long regionId,
        LocalDateTime appointmentStart,
        LocalDateTime appointmentEnd,
        String status,
        String payStatus,
        BigDecimal equivalentTotal,
        Integer totalBoxes,
        BigDecimal totalWeightKg,
        BigDecimal totalVolumeM3,
        BigDecimal totalAmount,
        Long waveId,
        String waveNo,
        Long vehicleId,
        String plateNumber,
        LocalDate deliveryDate,
        String remark,
        String cancelReason,
        String abnormalReason,
        LocalDateTime createdAt) {
}
