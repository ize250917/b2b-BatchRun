/**
 * 文件：VehicleRequest.java
 * 模块：dispatch（调度管理）
 * 作用：配送车辆的创建/更新请求体。更新时未传的字段保持原值；创建时载重/容积缺省为 0、
 *       status 缺省为 ENABLED。
 * 主要内容：
 *   - VehicleRequest：车辆请求 record。
 * 被谁使用：VehicleController、VehicleService。
 */
package com.dineflow.dispatch.dto;

import java.math.BigDecimal;

/**
 * 配送车辆的创建/更新请求体。
 *
 * @param plateNumber     车牌号，创建时必填（去空格并转大写）
 * @param loadCapacityKg  载重上限（kg），创建时缺省为 0
 * @param volumeCapacityM3 容积上限（m³），创建时缺省为 0
 * @param regionId        所属区域 id
 * @param defaultDriverId 默认司机 id（司机角色员工）
 * @param status          状态，取值 UserStatus（ENABLED/DISABLED），创建时缺省为 ENABLED
 * @param equivalentCapacity 当量上限（当量），创建时缺省为 0，不能为负数
 */
public record VehicleRequest(String plateNumber, BigDecimal loadCapacityKg, BigDecimal volumeCapacityM3,
                             Long regionId, Long defaultDriverId, String status, BigDecimal equivalentCapacity) {
}
