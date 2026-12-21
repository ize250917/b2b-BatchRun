package com.dineflow.order;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.cache.CacheService;
import com.dineflow.common.enums.EmployeeRole;
import com.dineflow.common.enums.OrderStatus;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.common.enums.WaveStatus;
import com.dineflow.dispatch.entity.DeliveryWave;
import com.dineflow.dispatch.entity.Vehicle;
import com.dineflow.dispatch.entity.WaveOrder;
import com.dineflow.dispatch.mapper.DeliveryWaveMapper;
import com.dineflow.dispatch.mapper.VehicleMapper;
import com.dineflow.dispatch.mapper.WaveOrderMapper;
import com.dineflow.order.dto.TaskAssignRequest;
import com.dineflow.order.dto.TaskDetailResponse;
import com.dineflow.order.dto.TaskStatusRequest;
import com.dineflow.order.entity.Order;
import com.dineflow.order.entity.OrderItem;
import com.dineflow.order.entity.OrderStatusLog;
import com.dineflow.order.mapper.OrderItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.order.mapper.OrderStatusLogMapper;
import com.dineflow.product.mapper.ProductMapper;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 管理端订单写操作：状态流转、取消回补库存、手工分车。
 */
@Service
@RequiredArgsConstructor
public class AdminTaskService {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStatusLogMapper statusLogMapper;
    private final DeliveryWaveMapper waveMapper;
    private final WaveOrderMapper waveOrderMapper;
    private final VehicleMapper vehicleMapper;
    private final EmployeeMapper employeeMapper;
    private final ProductMapper productMapper;
    private final OrderQueryService orderQueryService;
    /** 缓存服务：订单状态变化后删除订单详情缓存 */
    private final CacheService cacheService;

    /**
     * 状态流转（更新订单状态、记录状态日志）
     *
     * @param id         订单 ID
     * @param request    toStatus（目标状态）、reason（原因）
     * @param operatorId 当前管理员 ID
     */
    @Transactional
    public TaskDetailResponse updateStatus(Long id, TaskStatusRequest request, Long operatorId) {
        if (request == null || request.toStatus() == null || request.toStatus().isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "目标状态不能为空");
        }

        OrderStatus to = parseStatus(request.toStatus());
        if (to == OrderStatus.ASSIGNED) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请使用手工分车接口");
        }

        Order order = requireOrder(id);
        OrderStatus from = parseStatus(order.getStatus());
        TaskStateMachine.assertTransition(from, to);

        String reason = trimToNull(request.reason());
        if ((to == OrderStatus.ABNORMAL
                || to == OrderStatus.CANCELED
                || to == OrderStatus.PENDING_ASSIGN)
                && reason == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请填写原因");
        }

        if (to == OrderStatus.CANCELED) {
            restoreStockIfPaid(order);
            order.setCancelReason(reason);
        }
        if (to == OrderStatus.ABNORMAL) {
            order.setAbnormalReason(reason);
        }
        if (to == OrderStatus.PENDING_ASSIGN) {
            order.setWaveId(null);
            order.setAbnormalReason(reason);
        }

        order.setStatus(to.name());
        orderMapper.updateById(order);
        if (to == OrderStatus.PENDING_ASSIGN) {
            // updateById 默认忽略 null，需要显式把 wave_id 清空
            orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                    .eq(Order::getId, order.getId())
                    .set(Order::getWaveId, null));
        }
        writeLog(order.getId(), from, to, operatorId, reason);

        // 状态已变更：删除订单详情缓存，随后 detail() 会重新写入最新数据
        cacheService.delete(CacheService.orderDetailKey(id));
        return orderQueryService.detail(id);
    }

    /**
     * 手工分车：生成一条批次和一条装车顺序，订单变 ASSIGNED。
     *
     * @param id         订单 ID
     * @param request    vehicleId（车辆 ID，必填）、driverId（司机 ID，可不传）
     * @param operatorId 当前管理员 ID
     */
    @Transactional
    public TaskDetailResponse assign(Long id, TaskAssignRequest request, Long operatorId) {
        if (request == null || request.vehicleId() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择车辆");
        }

        Order order = requireOrder(id);
        if (order.getWaveId() != null) {
            throw new BizException(HttpStatus.CONFLICT, "订单已分车");
        }

        OrderStatus from = parseStatus(order.getStatus());
        TaskStateMachine.assertTransition(from, OrderStatus.ASSIGNED);

        Vehicle vehicle = vehicleMapper.selectById(request.vehicleId());
        if (vehicle == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "车辆不存在");
        }
        if (!UserStatus.ENABLED.name().equals(vehicle.getStatus())) {
            throw new BizException(HttpStatus.CONFLICT, "车辆已停用");
        }

        if (request.driverId() != null) {
            Employee driver = employeeMapper.selectById(request.driverId());
            if (driver == null) {
                throw new BizException(HttpStatus.NOT_FOUND, "司机不存在");
            }
            if (!EmployeeRole.DRIVER.name().equals(driver.getRole())) {
                throw new BizException(HttpStatus.BAD_REQUEST, "司机角色不正确");
            }
        }

        Long driverId = request.driverId() != null
                ? request.driverId() : vehicle.getDefaultDriverId();

        DeliveryWave wave = new DeliveryWave();
        wave.setWaveNo("WV" + LocalDateTime.now().format(FORMATTER)
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10_000)));
        wave.setDeliveryDate(order.getDeliveryDate());
        wave.setRegionId(order.getRegionId());
        wave.setVehicleId(vehicle.getId());
        wave.setDriverId(driverId);
        wave.setOrderCount(1);
        wave.setTotalBoxes(order.getTotalBoxes());
        wave.setTotalWeightKg(order.getTotalWeightKg());
        wave.setTotalVolumeM3(order.getTotalVolumeM3());
        wave.setLoadedCount(0);
        wave.setLoadingRate(BigDecimal.ZERO);
        wave.setStatus(WaveStatus.READY.name());
        wave.setAlgorithmDegraded(true); // 手工分车，不是算法分单
        wave.setVersion(0);
        wave.setCreatedAt(LocalDateTime.now());
        waveMapper.insert(wave);

        WaveOrder waveOrder = new WaveOrder();
        waveOrder.setWaveId(wave.getId());
        waveOrder.setOrderId(order.getId());
        waveOrder.setSortNo(1);
        waveOrder.setDistanceFromPrevKm(BigDecimal.ZERO);
        waveOrder.setDurationFromPrevMin(0);
        waveOrder.setLateRisk(false);
        waveOrderMapper.insert(waveOrder);

        order.setWaveId(wave.getId());
        order.setPushed(true);
        order.setStatus(OrderStatus.ASSIGNED.name());
        orderMapper.updateById(order);
        writeLog(order.getId(), from, OrderStatus.ASSIGNED, operatorId, "手工分车");

        // 分车后订单状态/批次已变化：删除订单详情缓存，随后重新写入最新数据
        cacheService.delete(CacheService.orderDetailKey(id));
        return orderQueryService.detail(id);
    }

    /**
     * 已支付订单取消时按明细回补库存，并把支付状态改为已退款。
     */
    private void restoreStockIfPaid(Order order) {
        if (!PayStatus.PAID.name().equals(order.getPayStatus())) {
            return;
        }
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, order.getId()));
        for (OrderItem item : items) {
            productMapper.updateStock(item.getProductId(), item.getQuantity());
        }
        order.setPayStatus(PayStatus.REFUNDED.name());
    }

    private void writeLog(Long orderId, OrderStatus from, OrderStatus to,
                          Long operatorId, String reason) {
        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(orderId);
        log.setFromStatus(from.name());
        log.setToStatus(to.name());
        log.setOperatorId(operatorId);
        log.setRemark(reason == null ? to.name() : reason);
        log.setCreatedAt(LocalDateTime.now());
        statusLogMapper.insert(log);
    }

    private Order requireOrder(Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    private OrderStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "订单状态不能为空");
        }
        try {
            return OrderStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BizException(HttpStatus.BAD_REQUEST, "订单状态不合法");
        }
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
