package com.dineflow.customer.dto;

import com.dineflow.common.PageQuery;

/**
 * Customer list filters. {@code keyword} matches name, contact name or phone.
 */
public class CustomerQuery extends PageQuery {

    private String keyword;
    private Long regionId;
    private String status;
    private Boolean hasArrears;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Long getRegionId() {
        return regionId;
    }

    public void setRegionId(Long regionId) {
        this.regionId = regionId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getHasArrears() {
        return hasArrears;
    }

    public void setHasArrears(Boolean hasArrears) {
        this.hasArrears = hasArrears;
    }
}
