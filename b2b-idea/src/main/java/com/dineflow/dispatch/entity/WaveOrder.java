/**
 * 文件：WaveOrder.java
 * 模块：dispatch（调度管理）
 * 作用：定义波次与订单的关联实体，对应数据库表 wave_order。它记录一个波次内各订单的
 *       配送先后顺序，以及相对上一站的预计送达时间、距离和时长，是路线排序的结果落点。
 * 主要内容：
 *   - WaveOrder：波次订单关联实体，含配送顺序、预计送达时间、相邻站点距离/时长、迟到风险标记。
 * 约定：sortNo 从 1 开始递增，表示配送顺序。
 * 被谁使用：DataSeeder。
 */
package com.dineflow.dispatch.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("wave_order")
public class WaveOrder {

    /**
     * 主键，自增，对应列 id。
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属波次 id，外键指向 delivery_wave.id，对应列 wave_id。
     */
    private Long waveId;

    /**
     * 订单 id，外键指向 order.id，对应列 order_id。
     */
    private Long orderId;

    /**
     * 配送顺序号，从 1 开始递增，对应列 sort_no。
     */
    private Integer sortNo;

    /**
     * 预计送达时间，对应列 eta。
     */
    private LocalDateTime eta;

    /**
     * 距上一站的距离，单位千米（km），首站为距仓库的距离，对应列 distance_from_prev_km。
     */
    private BigDecimal distanceFromPrevKm;

    /**
     * 距上一站的行驶时长，单位分钟，对应列 duration_from_prev_min。
     */
    private Integer durationFromPrevMin;

    /**
     * 是否有迟到风险，对应列 late_risk。
     */
    private Boolean lateRisk;
}
