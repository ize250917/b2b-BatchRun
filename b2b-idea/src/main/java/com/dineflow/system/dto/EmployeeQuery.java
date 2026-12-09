package com.dineflow.system.dto;

import com.dineflow.common.PageQuery;

/**
 * Employee list filters. {@code keyword} matches name, username or phone.
 */
public class EmployeeQuery extends PageQuery {

    private String keyword;
    private String role;
    private String status;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
