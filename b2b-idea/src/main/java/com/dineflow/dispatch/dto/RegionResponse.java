/**
 * 文件：RegionResponse.java
 * 模块：dispatch（调度管理）
 * 作用：配送区域的响应体，把区域实体转换为前端所需的展示字段。
 * 主要内容：
 *   - RegionResponse：区域响应 record；
 *   - from：由 Region 实体构造响应。
 * 被谁使用：RegionController、RegionService。
 */
package com.dineflow.dispatch.dto;

import com.dineflow.dispatch.entity.Region;

import java.math.BigDecimal;

/**
 * 配送区域响应体。
 *
 * @param id       区域 id
 * @param name     区域名称
 * @param depotLng 仓库/集散点经度
 * @param depotLat 仓库/集散点纬度
 * @param sort     排序号
 * @param status   状态
 */
public record RegionResponse(Long id, String name, BigDecimal depotLng, BigDecimal depotLat,
                             Integer sort, String status) {

    /**
     * 由区域实体构造响应体。
     *
     * @param region 区域实体
     * @return 区域响应对象
     */
    public static RegionResponse from(Region region) {
        return new RegionResponse(region.getId(), region.getName(), region.getDepotLng(),
                region.getDepotLat(), region.getSort(), region.getStatus());
    }
}
