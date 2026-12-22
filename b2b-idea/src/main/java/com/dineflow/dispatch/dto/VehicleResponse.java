/**
 * 文件：VehicleResponse.java
 * 模块：dispatch（调度管理）
 * 作用：配送车辆的响应体，把车辆实体及其所属区域名称、默认司机姓名聚合为前端展示字段。
 * 主要内容：
 *   - VehicleResponse：车辆响应 record；
 *   - from：由 Vehicle 实体、区域名称、司机姓名构造响应。
 * 约定：loadingRate 本期为演示占位值，前端自行 mock 真实装载率。
 * 被谁使用：VehicleController、VehicleService。
 */
package com.dineflow.dispatch.dto;

import com.dineflow.dispatch.entity.Vehicle;

import java.math.BigDecimal;

/**
 * 配送车辆响应体。
 *
 * @param id               车辆 id
 * @param plateNumber      车牌号
 * @param loadCapacityKg   载重上限（kg）
 * @param volumeCapacityM3 容积上限（m³）
 * @param regionId         所属区域 id
 * @param regionName       所属区域名称
 * @param defaultDriverId  默认司机 id
 * @param driverName       默认司机姓名
 * @param status           状态
 * @param loadingRate      装载率（本期为演示占位值 0）
 * @param equivalentCapacity 当量上限（当量）
 */
public record VehicleResponse(Long id, String plateNumber, BigDecimal loadCapacityKg,
                              BigDecimal volumeCapacityM3, Long regionId, String regionName,
                              Long defaultDriverId, String driverName, String status,
                              BigDecimal loadingRate, BigDecimal equivalentCapacity) {

    /**
     * 由车辆实体及关联名称构造响应体。
     * 装载率本期为演示占位值，前端会 mock 真实数值。
     *
     * @param vehicle    车辆实体
     * @param regionName 所属区域名称
     * @param driverName 默认司机姓名
     * @return 车辆响应对象
     */
    public static VehicleResponse from(Vehicle vehicle, String regionName, String driverName) {
        return new VehicleResponse(vehicle.getId(), vehicle.getPlateNumber(),
                vehicle.getLoadCapacityKg(), vehicle.getVolumeCapacityM3(), vehicle.getRegionId(),
                regionName, vehicle.getDefaultDriverId(), driverName, vehicle.getStatus(),
                BigDecimal.ZERO, vehicle.getEquivalentCapacity());
    }
}
