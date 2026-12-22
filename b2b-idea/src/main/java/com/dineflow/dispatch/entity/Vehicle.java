/**
 * 文件：Vehicle.java
 * 模块：dispatch（调度管理）
 * 作用：定义配送车辆实体，对应数据库表 vehicle。车辆归属某个区域，记录载重/容积上限，
 *       并可指定默认司机，是配送波次执行路线的运力来源。
 * 主要内容：
 *   - Vehicle：车辆实体，含车牌号、载重/容积上限、所属区域、默认司机、启用状态。
 * 约定：plateNumber 唯一；defaultDriverId 指向 system.employee 中司机角色的员工。
 * 被谁使用：VehicleService、RegionService（删除引用检查）、DataSeeder。
 */
package com.dineflow.dispatch.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("vehicle")
public class Vehicle {

    /**
     * 主键，自增，对应列 id。
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 车牌号，唯一，对应列 plate_number。
     */
    private String plateNumber;

    /**
     * 载重上限，单位千克（kg），对应列 load_capacity_kg。
     */
    private BigDecimal loadCapacityKg;

    /**
     * 容积上限，单位立方米（m³），对应列 volume_capacity_m3。
     */
    private BigDecimal volumeCapacityM3;

    /**
     * 所属区域 id，外键指向 region.id，对应列 region_id。
     */
    private Long regionId;

    /**
     * 默认司机 id，外键指向 system.employee.id（司机角色），对应列 default_driver_id。
     */
    private Long defaultDriverId;

    /**
     * 状态，取值 UserStatus（ENABLED/DISABLED），对应列 status。
     */
    private String status;

    /**
     * 当量上限：车辆单次最多可装载的当量总数，对应列 equivalent_capacity。
     */
    private BigDecimal equivalentCapacity;
}
