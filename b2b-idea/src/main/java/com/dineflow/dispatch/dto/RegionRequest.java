/**
 * 文件：RegionRequest.java
 * 模块：dispatch（调度管理）
 * 作用：配送区域的创建/更新请求体。更新时未传的字段保持原值；创建时 sort 缺省为 0、
 *       status 缺省为 ENABLED。
 * 主要内容：
 *   - RegionRequest：区域请求 record。
 * 被谁使用：RegionController、RegionService。
 */
package com.dineflow.dispatch.dto;

import java.math.BigDecimal;

/**
 * 配送区域的创建/更新请求体。
 *
 * @param name     区域名称，创建时必填；更新时可为 null 表示不修改
 * @param depotLng 仓库/集散点经度
 * @param depotLat 仓库/集散点纬度
 * @param sort     排序号，越小越靠前，创建时缺省为 0
 * @param status   状态，取值 UserStatus（ENABLED/DISABLED），创建时缺省为 ENABLED
 */
public record RegionRequest(String name, BigDecimal depotLng, BigDecimal depotLat,
                            Integer sort, String status) {
}
