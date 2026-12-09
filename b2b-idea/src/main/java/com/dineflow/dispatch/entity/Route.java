/**
 * 文件：Route.java
 * 模块：dispatch（调度管理）
 * 作用：定义路线计算结果实体，对应数据库表 route。记录某个波次经路径规划算法算出的
 *       完整行驶路线（折线、总距离、总时长），以及与基准方案的对比优化效果。
 * 主要内容：
 *   - Route：路线实体，含总距离/时长、折线、算法名与参数、基准距离与优化百分比、计算耗时。
 * 约定：algorithmParams 为 JSON 字符串，保存算法可调参数；improvementPercent 表示相对基准距离的优化幅度。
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
@TableName("route")
public class Route {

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
     * 路线版本号，对应列 version。
     */
    private Integer version;

    /**
     * 路线总距离，单位千米（km），对应列 total_distance_km。
     */
    private BigDecimal totalDistanceKm;

    /**
     * 路线总时长，单位分钟，对应列 total_duration_min。
     */
    private Integer totalDurationMin;

    /**
     * 路线折线（编码后的坐标串），对应列 polyline。
     */
    private String polyline;

    /**
     * 使用的算法名称，对应列 algorithm。
     */
    private String algorithm;

    /**
     * 算法参数（JSON 字符串），对应列 algorithm_params。
     */
    private String algorithmParams;

    /**
     * 基准方案距离，单位千米（km），用于对比优化效果，对应列 baseline_distance_km。
     */
    private BigDecimal baselineDistanceKm;

    /**
     * 相对基准距离的优化百分比，对应列 improvement_percent。
     */
    private BigDecimal improvementPercent;

    /**
     * 算法计算耗时，单位毫秒（ms），对应列 compute_ms。
     */
    private Integer computeMs;

    /**
     * 创建时间，对应列 created_at。
     */
    private LocalDateTime createdAt;
}
