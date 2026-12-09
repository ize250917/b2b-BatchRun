package com.dineflow.order.dto;

import com.dineflow.common.PageQuery;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 管理端订单列表筛选条件。
 *
 * <p>支持：订单号、订单状态、商户名称、下单日期范围。</p>
 */
public class TaskQuery extends PageQuery {

    /** 订单号，模糊匹配 */
    private String orderNo;

    /** 订单状态，取值见 OrderStatus */
    private String status;

    /** 商户名称，模糊匹配 */
    private String customerName;

    /** 下单日期开始，yyyy-MM-dd */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    /** 下单日期结束，yyyy-MM-dd，包含当天 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }
}
