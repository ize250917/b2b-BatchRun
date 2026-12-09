package com.dineflow.order.dto;

import com.dineflow.common.PageQuery;

/**
 * 小程序我的订单筛选条件。
 *
 * <p>status 不传时默认不返回已取消订单；传 CANCELED 可查看已取消。</p>
 */
public class MobileOrderQuery extends PageQuery {

    /** 订单状态，取值见 OrderStatus */
    private String status;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
