/**
 * 文件：DeliveryWave.java
 * 模块：dispatch（调度管理）
 * 作用：定义配送波次实体，对应数据库表 delivery_wave。波次把同一区域、同一配送日期的
 *       一批订单聚合到一辆车、一名司机身上，并汇总箱数、重量、体积、装载率等统计口径。
 * 主要内容：
 *   - DeliveryWave：波次实体，含波次编号、配送日期、车辆/司机、订单与装载汇总、状态、算法降级标记、版本号。
 * 约定：status 取值 WaveStatus（PENDING/READY/DEPARTED/COMPLETED/VOID）；loadingRate 为 0~1 的装载率。
 * 被谁使用：VehicleService（删除引用检查）、DataSeeder。
 */
package com.dineflow.dispatch.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("delivery_wave")
public class DeliveryWave {

    /**
     * 主键，自增，对应列 id。
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 波次编号，对应列 wave_no。
     */
    private String waveNo;

    /**
     * 配送日期，对应列 delivery_date。
     */
    private LocalDate deliveryDate;

    /**
     * 配送区域 id，外键指向 region.id，对应列 region_id。
     */
    private Long regionId;

    /**
     * 车辆 id，外键指向 vehicle.id，对应列 vehicle_id。
     */
    private Long vehicleId;

    /**
     * 司机 id，外键指向 system.employee.id，对应列 driver_id。
     */
    private Long driverId;

    /**
     * 波次包含的订单数量，对应列 order_count。
     */
    private Integer orderCount;

    /**
     * 总箱数，对应列 total_boxes。
     */
    private Integer totalBoxes;

    /**
     * 总重量，单位千克（kg），对应列 total_weight_kg。
     */
    private BigDecimal totalWeightKg;

    /**
     * 总体积，单位立方米（m³），对应列 total_volume_m3。
     */
    private BigDecimal totalVolumeM3;

    /**
     * 已装车条目数，对应列 loaded_count。
     */
    private Integer loadedCount;

    /**
     * 装载率，0~1 之间的小数，对应列 loading_rate。
     */
    private BigDecimal loadingRate;

    /**
     * 波次状态，取值 WaveStatus（PENDING/READY/DEPARTED/COMPLETED/VOID），对应列 status。
     */
    private String status;

    /**
     * 是否发生算法降级（true 表示最优算法不可用，退化为兜底/人工方案），对应列 algorithm_degraded。
     */
    private Boolean algorithmDegraded;

    /**
     * 版本号，用于乐观锁/并发控制，对应列 version。
     */
    private Integer version;

    /**
     * 创建时间，对应列 created_at。
     */
    private LocalDateTime createdAt;
}
