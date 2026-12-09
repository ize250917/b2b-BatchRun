package com.dineflow.mobile.dto;

import com.dineflow.common.PageQuery;

/**
 * 小程序商品列表筛选条件。
 */
public class MobileProductQuery extends PageQuery {

    private Long categoryId;
    private String keyword;

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
}
