/**
 * 文件：Region.java
 * 模块：dispatch（调度管理）
 * 作用：定义配送区域实体，对应数据库表 region。区域是调度的地理划分单元，
 *       每个区域有一个仓库/集散点坐标（经纬度），车辆、客户地址、配送波次都归属到某个区域。
 * 主要内容：
 *   - Region：区域实体，含名称、仓库坐标、排序号、启用状态。
 * 约定：status 复用 UserStatus 枚举（ENABLED/DISABLED）；sort 越小在列表越靠前。
 * 被谁使用：RegionService、VehicleService、DataSeeder。
 */
package com.dineflow.dispatch.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("region")
public class Region {

    /**
     * 主键，自增，对应列 id。
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 区域名称，对应列 name。
     */
    private String name;

    /**
     * 仓库/集散点经度，对应列 depot_lng。
     */
    private BigDecimal depotLng;

    /**
     * 仓库/集散点纬度，对应列 depot_lat。
     */
    private BigDecimal depotLat;

    /**
     * 排序号，越小越靠前，对应列 sort。
     */
    private Integer sort;

    /**
     * 状态，取值 UserStatus（ENABLED/DISABLED），对应列 status。
     */
    private String status;
}
