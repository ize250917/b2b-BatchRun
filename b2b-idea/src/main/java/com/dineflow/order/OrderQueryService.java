package com.dineflow.order;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dineflow.common.BizException;
import com.dineflow.common.cache.CacheService;
import com.dineflow.common.PageQuery;
import com.dineflow.common.PageResult;
import com.dineflow.common.enums.OrderStatus;
import com.dineflow.customer.entity.Customer;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.dispatch.entity.DeliveryWave;
import com.dineflow.dispatch.entity.Vehicle;
import com.dineflow.dispatch.mapper.DeliveryWaveMapper;
import com.dineflow.dispatch.mapper.VehicleMapper;
import com.dineflow.order.dto.TaskDetailResponse;
import com.dineflow.order.dto.TaskItemResponse;
import com.dineflow.order.dto.TaskQuery;
import com.dineflow.order.dto.TaskResponse;
import com.dineflow.order.dto.TaskReviewResponse;
import com.dineflow.order.dto.TaskStatusLogResponse;
import com.dineflow.order.dto.TaskWaveResponse;
import com.dineflow.order.entity.Order;
import com.dineflow.order.entity.OrderItem;
import com.dineflow.order.entity.OrderStatusLog;
import com.dineflow.order.mapper.OrderItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.order.mapper.OrderStatusLogMapper;
import com.dineflow.review.entity.DeliveryReview;
import com.dineflow.review.mapper.DeliveryReviewMapper;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 管理端订单查询：只读，不做任何状态修改。
 */
@Service
@RequiredArgsConstructor
public class OrderQueryService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStatusLogMapper statusLogMapper;
    private final CustomerMapper customerMapper;
    private final DeliveryWaveMapper waveMapper;
    private final VehicleMapper vehicleMapper;
    private final EmployeeMapper employeeMapper;
    private final DeliveryReviewMapper reviewMapper;
    /** 缓存服务：订单详情读缓存/写缓存，Redis 不可用时自动降级查库 */
    private final CacheService cacheService;

    /**
     * 订单列表。
     *
     * <p>筛选：订单号（模糊）、订单状态、商户名称（模糊）、下单日期范围。</p>
     */
    @Transactional(readOnly = true)
    public PageResult<TaskResponse> list(TaskQuery query) {
        query.normalize();

        if (query.getStartDate() != null && query.getEndDate() != null
                && query.getStartDate().isAfter(query.getEndDate())) {
            throw new BizException(HttpStatus.BAD_REQUEST, "开始日期不能晚于结束日期");
        }

        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<>();

        String orderNo = trimToNull(query.getOrderNo());
        if (orderNo != null) {
            wrapper.like(Order::getOrderNo, orderNo);
        }

        String status = statusFilter(query.getStatus());
        if (status != null) {
            wrapper.eq(Order::getStatus, status);
        }

        String customerName = trimToNull(query.getCustomerName());
        if (customerName != null) {
            List<Long> customerIds = customerMapper.selectList(
                            new LambdaQueryWrapper<Customer>()
                                    .like(Customer::getName, customerName))
                    .stream()
                    .map(Customer::getId)
                    .toList();
            if (customerIds.isEmpty()) {
                return new PageResult<>(query.getPage(), query.getSize(), 0, List.of());
            }
            wrapper.in(Order::getCustomerId, customerIds);
        }

        if (query.getStartDate() != null) {
            wrapper.ge(Order::getCreatedAt, query.getStartDate().atStartOfDay());
        }
        if (query.getEndDate() != null) {
            wrapper.lt(Order::getCreatedAt, query.getEndDate().plusDays(1).atStartOfDay());
        }

        wrapper.orderByDesc(Order::getCreatedAt).orderByDesc(Order::getId);

        Page<Order> page = orderMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);

        return pageResult(page, query.getPage(), query.getSize());
    }

    /**
     * 小程序订单列表：只查当前商户，默认不显示已取消订单。
     */
    @Transactional(readOnly = true)
    public PageResult<TaskResponse> listForCustomer(Long customerId, String status,
                                                    PageQuery pageQuery) {
        pageQuery.normalize();

        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getCustomerId, customerId);

        String statusFilter = statusFilter(status);
        if (statusFilter != null) {
            wrapper.eq(Order::getStatus, statusFilter);
        } else {
            wrapper.ne(Order::getStatus, OrderStatus.CANCELED.name());
        }

        wrapper.orderByDesc(Order::getCreatedAt).orderByDesc(Order::getId);

        Page<Order> page = orderMapper.selectPage(
                new Page<>(pageQuery.getPage(), pageQuery.getSize()), wrapper);
        return pageResult(page, pageQuery.getPage(), pageQuery.getSize());
    }

    /**
     * 订单详情：基础信息 + 明细 + 状态时间轴 + 批次/车辆。
     */
    @Transactional(readOnly = true)
    public TaskDetailResponse detail(Long id) {
        // 先读 Redis 缓存（key: task:status:{orderId}）：命中直接返回，
        // 命中的是空值标记时说明订单不存在（防缓存穿透），直接抛 404
        String cacheKey = CacheService.orderDetailKey(id);
        CacheService.CacheResult<TaskDetailResponse> cached =
                cacheService.get(cacheKey, TaskDetailResponse.class);
        if (cached.hit()) {
            if (cached.value() == null) {
                throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
            }
            return cached.value();
        }

        Order order = orderMapper.selectById(id);
        if (order == null) {
            // 缓存空值标记，防止同一不存在的订单 id 反复穿透到数据库
            cacheService.setNull(cacheKey, CacheService.NULL_VALUE_TTL);
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }

        Customer customer = customerMapper.selectById(order.getCustomerId());
        DeliveryWave wave = order.getWaveId() == null
                ? null : waveMapper.selectById(order.getWaveId());
        Vehicle vehicle = wave == null || wave.getVehicleId() == null
                ? null : vehicleMapper.selectById(wave.getVehicleId());
        Employee driver = wave == null || wave.getDriverId() == null
                ? null : employeeMapper.selectById(wave.getDriverId());

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, id)
                        .orderByAsc(OrderItem::getId));

        List<OrderStatusLog> logs = statusLogMapper.selectList(
                new LambdaQueryWrapper<OrderStatusLog>()
                        .eq(OrderStatusLog::getOrderId, id)
                        .orderByAsc(OrderStatusLog::getCreatedAt)
                        .orderByAsc(OrderStatusLog::getId));

        DeliveryReview review = reviewMapper.selectOne(new LambdaQueryWrapper<DeliveryReview>()
                .eq(DeliveryReview::getOrderId, id));

        Map<Long, Vehicle> vehicles = vehicle == null
                ? Map.of() : Map.of(vehicle.getId(), vehicle);

        TaskDetailResponse detail = new TaskDetailResponse(
                toTaskResponse(order,
                        customer == null ? null : customer.getName(),
                        wave, vehicles),
                items.stream().map(this::toItemResponse).toList(),
                logs.stream().map(this::toLogResponse).toList(),
                toWaveResponse(wave, vehicle, driver),
                toReviewResponse(review));
        // 查库结果写入缓存（TTL 10 分钟），后续同一订单详情直接走 Redis
        cacheService.set(cacheKey, detail, CacheService.ORDER_DETAIL_TTL);
        return detail;
    }

    // ------------------------------------------------------------ 组装

    private PageResult<TaskResponse> pageResult(Page<Order> page, int pageNo, int size) {
        List<Order> orders = page.getRecords();
        Map<Long, String> customerNames = customerNames(orders);
        Map<Long, DeliveryWave> waves = waves(orders);
        Map<Long, Vehicle> vehicles = vehicles(waves.values());

        List<TaskResponse> records = orders.stream()
                .map(order -> toTaskResponse(
                        order,
                        customerNames.get(order.getCustomerId()),
                        order.getWaveId() == null ? null : waves.get(order.getWaveId()),
                        vehicles))
                .toList();

        return new PageResult<>(pageNo, size, page.getTotal(), records);
    }

    private TaskResponse toTaskResponse(Order order, String customerName,
                                        DeliveryWave wave, Map<Long, Vehicle> vehicles) {
        Vehicle vehicle = wave == null || wave.getVehicleId() == null
                ? null : vehicles.get(wave.getVehicleId());

        return new TaskResponse(
                order.getId(),
                order.getOrderNo(),
                order.getCustomerId(),
                customerName,
                order.getContactNameSnapshot(),
                order.getContactPhoneSnapshot(),
                order.getAddressSnapshot(),
                order.getRegionId(),
                order.getAppointmentStart(),
                order.getAppointmentEnd(),
                order.getStatus(),
                order.getPayStatus(),
                order.getEquivalentTotal(),
                order.getTotalBoxes(),
                order.getTotalWeightKg(),
                order.getTotalVolumeM3(),
                order.getTotalAmount(),
                order.getWaveId(),
                wave == null ? null : wave.getWaveNo(),
                vehicle == null ? null : vehicle.getId(),
                vehicle == null ? null : vehicle.getPlateNumber(),
                order.getDeliveryDate(),
                order.getRemark(),
                order.getCancelReason(),
                order.getAbnormalReason(),
                order.getCreatedAt());
    }

    private TaskItemResponse toItemResponse(OrderItem item) {
        return new TaskItemResponse(
                item.getId(),
                item.getProductId(),
                item.getProductNameSnapshot(),
                item.getUnitPriceSnapshot(),
                item.getSpecSnapshot(),
                item.getQuantity(),
                item.getAmount(),
                item.getBoxWeightKg(),
                item.getBoxVolumeM3(),
                item.getEquivalentFactor(),
                item.getEquivalentTotal());
    }

    private TaskStatusLogResponse toLogResponse(OrderStatusLog log) {
        String operatorName = null;
        if (log.getOperatorId() != null) {
            Customer customer = customerMapper.selectById(log.getOperatorId());
            if (customer != null) {
                operatorName = customer.getName();
            } else {
                Employee employee = employeeMapper.selectById(log.getOperatorId());
                if (employee != null) {
                    operatorName = employee.getName();
                }
            }
        }
        return new TaskStatusLogResponse(
                log.getId(),
                log.getFromStatus(),
                log.getToStatus(),
                log.getOperatorId(),
                operatorName,
                log.getRemark(),
                log.getCreatedAt());
    }

    private TaskWaveResponse toWaveResponse(DeliveryWave wave, Vehicle vehicle, Employee driver) {
        if (wave == null) {
            return null;
        }
        return new TaskWaveResponse(
                wave.getId(),
                wave.getWaveNo(),
                wave.getStatus(),
                wave.getDeliveryDate(),
                wave.getVehicleId(),
                vehicle == null ? null : vehicle.getPlateNumber(),
                wave.getDriverId(),
                driver == null ? null : driver.getName(),
                wave.getOrderCount(),
                wave.getLoadingRate(),
                wave.getCreatedAt());
    }

    private TaskReviewResponse toReviewResponse(DeliveryReview review) {
        if (review == null) {
            return null;
        }
        return new TaskReviewResponse(
                review.getId(),
                review.getRating(),
                review.getContent(),
                review.getTags(),
                review.getCreatedAt());
    }

    // ------------------------------------------------------------ 批量查询

    private Map<Long, String> customerNames(List<Order> orders) {
        List<Long> ids = orders.stream()
                .map(Order::getCustomerId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return customerMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Customer::getId, Customer::getName, (a, b) -> a));
    }

    private Map<Long, DeliveryWave> waves(List<Order> orders) {
        List<Long> ids = orders.stream()
                .map(Order::getWaveId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return waveMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(DeliveryWave::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, Vehicle> vehicles(Collection<DeliveryWave> waves) {
        List<Long> ids = waves.stream()
                .map(DeliveryWave::getVehicleId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return vehicleMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Vehicle::getId, Function.identity(), (a, b) -> a));
    }

    private String statusFilter(String value) {
        String status = trimToNull(value);
        if (status == null) {
            return null;
        }
        try {
            return OrderStatus.valueOf(status.toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException e) {
            throw new BizException(HttpStatus.BAD_REQUEST, "订单状态不合法");
        }
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
