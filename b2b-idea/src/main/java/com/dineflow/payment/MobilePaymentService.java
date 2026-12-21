package com.dineflow.payment;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.cache.CacheService;
import com.dineflow.common.enums.OrderStatus;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.order.entity.Order;
import com.dineflow.order.entity.OrderItem;
import com.dineflow.order.entity.OrderStatusLog;
import com.dineflow.order.mapper.OrderItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.order.mapper.OrderStatusLogMapper;
import com.dineflow.payment.dto.PayResponse;
import com.dineflow.payment.entity.PaymentRecord;
import com.dineflow.payment.mapper.PaymentRecordMapper;
import com.dineflow.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 模拟支付：幂等、扣库存、订单从待付款变为待分配。
 */
@Service
@RequiredArgsConstructor
public class MobilePaymentService {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final ProductMapper productMapper;
    /** 缓存服务：支付后删除订单详情缓存 */
    private final CacheService cacheService;

    @Transactional
    public PayResponse pay(Long orderId, Long customerId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !customerId.equals(order.getCustomerId())) {
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }

        if (PayStatus.PAID.name().equals(order.getPayStatus())) {
            PaymentRecord existing = paymentRecordMapper.selectOne(
                    new LambdaQueryWrapper<PaymentRecord>()
                            .eq(PaymentRecord::getOrderId, orderId));
            return new PayResponse(order.getId(), order.getOrderNo(), order.getPayStatus(),
                    order.getStatus(), existing == null ? null : existing.getPaymentNo());
        }

        if (!OrderStatus.PENDING_PAYMENT.name().equals(order.getStatus())) {
            throw new BizException(HttpStatus.CONFLICT, "订单状态不允许支付");
        }

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));

        PaymentRecord payment = new PaymentRecord();
        payment.setPaymentNo("PAY" + LocalDateTime.now().format(FORMATTER) + orderId);
        payment.setOrderId(orderId);
        payment.setAmount(order.getTotalAmount());
        payment.setPayMethod("MOCK");
        payment.setPayStatus(PayStatus.PAID.name());
        payment.setPaidAt(LocalDateTime.now());
        payment.setCreatedAt(LocalDateTime.now());
        paymentRecordMapper.insert(payment);

        for (OrderItem item : items) {
            int updated = productMapper.updateStock(item.getProductId(), -item.getQuantity());
            if (updated == 0) {
                // 抛出运行时异常，整单回滚（支付记录、已扣库存都回滚）
                throw new BizException(HttpStatus.CONFLICT, "库存不足");
            }
        }

        order.setStatus(OrderStatus.PENDING_ASSIGN.name());
        order.setPayStatus(PayStatus.PAID.name());
        orderMapper.updateById(order);

        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(orderId);
        log.setFromStatus(OrderStatus.PENDING_PAYMENT.name());
        log.setToStatus(OrderStatus.PENDING_ASSIGN.name());
        log.setOperatorId(customerId);
        log.setRemark("模拟支付成功");
        log.setCreatedAt(LocalDateTime.now());
        orderStatusLogMapper.insert(log);

        // 支付后订单状态变为待分配：删除订单详情缓存
        cacheService.delete(CacheService.orderDetailKey(orderId));
        return new PayResponse(order.getId(), order.getOrderNo(), order.getPayStatus(),
                order.getStatus(), payment.getPaymentNo());
    }
}
