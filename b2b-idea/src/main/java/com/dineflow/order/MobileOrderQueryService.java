package com.dineflow.order;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.PageResult;
import com.dineflow.order.dto.MobileOrderQuery;
import com.dineflow.order.dto.TaskDetailResponse;
import com.dineflow.order.dto.TaskResponse;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 小程序订单查询：只允许查当前商户自己的订单。
 */
@Service
@RequiredArgsConstructor
public class MobileOrderQueryService {

    private final OrderMapper orderMapper;
    private final OrderQueryService orderQueryService;

    @Transactional(readOnly = true)
    public PageResult<TaskResponse> list(Long customerId, MobileOrderQuery query) {
        return orderQueryService.listForCustomer(customerId, query.getStatus(), query);
    }

    @Transactional(readOnly = true)
    public TaskDetailResponse detail(Long id, Long customerId) {
        Order order = orderMapper.selectById(id);
        if (order == null || !customerId.equals(order.getCustomerId())) {
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        return orderQueryService.detail(id);
    }

    /**
     * 按订单号查询：给智能客服的 query_order 工具用。
     */
    @Transactional(readOnly = true)
    public TaskDetailResponse detailByNo(String orderNo, Long customerId) {
        Order order = orderMapper.selectOne(new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, orderNo));
        if (order == null || !customerId.equals(order.getCustomerId())) {
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        return orderQueryService.detail(order.getId());
    }
}
