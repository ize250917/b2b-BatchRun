/**
 * 文件：ProductQuery.java
 * 模块：product（商品/库存管理）
 * 作用：商品列表查询的筛选条件，继承分页参数（page/size）。
 * 主要内容：
 *   - keyword：关键字（匹配名称或条码）；
 *   - categoryId：分类筛选；
 *   - status：状态筛选；
 *   - lowStock：低库存筛选。
 * 依赖：PageQuery。
 * 被谁使用：ProductController、ProductService。
 */
package com.dineflow.product.dto;

import com.dineflow.common.PageQuery;

/**
 * 商品列表筛选条件。keyword 匹配名称或条码；lowStock=true 时仅返回库存小于等于预警阈值的商品。
 */
public class ProductQuery extends PageQuery {

    /** 关键字，模糊匹配商品名称或条码 */
    private String keyword;

    /** 分类 ID，按分类精确筛选 */
    private Long categoryId;

    /** 状态，取值 ProductStatus（ON_SALE/OFF_SALE） */
    private String status;

    /** 是否只查低库存商品（true 时过滤出库存小于等于预警阈值的商品） */
    private Boolean lowStock;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getLowStock() {
        return lowStock;
    }

    public void setLowStock(Boolean lowStock) {
        this.lowStock = lowStock;
    }
}
