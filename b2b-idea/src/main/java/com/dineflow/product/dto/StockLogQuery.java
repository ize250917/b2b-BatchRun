/**
 * 文件：StockLogQuery.java
 * 模块：product（商品/库存管理）
 * 作用：库存流水查询的筛选条件，继承分页参数（page/size），支持按商品、类型与时间范围过滤。
 * 主要内容：
 *   - productId：商品筛选；
 *   - type：变动类型筛选；
 *   - from / to：时间范围（含边界）。
 * 依赖：PageQuery。
 * 被谁使用：StockLogController、StockService。
 */
package com.dineflow.product.dto;

import com.dineflow.common.PageQuery;

/**
 * Stock log list filters. {@code from}/{@code to} accept {@code yyyy-MM-dd} or an ISO
 * date-time ({@code yyyy-MM-ddTHH:mm:ss} / space separated); the range is inclusive.
 */
public class StockLogQuery extends PageQuery {

    /** 商品 ID，按商品精确筛选 */
    private Long productId;

    /** 变动类型，取值 StockChangeType（ORDER/CANCEL/ADJUST/REPLENISH） */
    private String type;

    /** 起始时间（含），支持 yyyy-MM-dd 或日期时间格式 */
    private String from;

    /** 结束时间（含），支持 yyyy-MM-dd 或日期时间格式 */
    private String to;

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getFrom() {
        return from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public String getTo() {
        return to;
    }

    public void setTo(String to) {
        this.to = to;
    }
}
