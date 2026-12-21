/**
 * 文件：ReviewService.java
 * 模块：review（评价模块）
 * 作用：评价业务：小程序提交评价、管理端分页查询评价、按车辆统计评分汇总。
 * 主要内容：
 *   - create：校验订单归属与状态后写入评价（一单一评），车辆/司机取自订单批次；
 *   - list：管理端评价列表，支持车辆、评分、评价日期范围筛选；
 *   - summary：平均分、评价数、1–5 星分布；
 *   - 内嵌请求/响应类型：ReviewRequest、ReviewResponse、ReviewQuery、ReviewSummaryResponse。
 * 依赖：DeliveryReviewMapper、OrderMapper、DeliveryWaveMapper、CustomerMapper、VehicleMapper、EmployeeMapper。
 * 被谁使用：MobileReviewController、AdminReviewController。
 */
package com.dineflow.review;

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
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.review.entity.DeliveryReview;
import com.dineflow.review.mapper.DeliveryReviewMapper;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 评价业务服务。
 */
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final DeliveryReviewMapper reviewMapper;
    private final OrderMapper orderMapper;
    private final DeliveryWaveMapper waveMapper;
    private final CustomerMapper customerMapper;
    private final VehicleMapper vehicleMapper;
    private final EmployeeMapper employeeMapper;
    /** 缓存服务：评价汇总读缓存、新增评价后删除详情与汇总缓存 */
    private final CacheService cacheService;

    /**
     * 小程序提交评价。
     *
     * <p>规则：订单必须属于当前商户且状态为 COMPLETED；一个订单只能评价一次；
     * customerId 从订单取，vehicleId / driverId 从订单批次取。</p>
     *
     * @param orderId    订单 ID
     * @param request    评分（1–5）、评价内容、标签
     * @param customerId 当前登录商户 ID
     * @return 新创建的评价视图
     */
    @Transactional
    public ReviewResponse create(Long orderId, ReviewRequest request, Long customerId) {
        if (request == null || request.rating() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请填写评分");
        }
        int rating = request.rating();
        if (rating < 1 || rating > 5) {
            throw new BizException(HttpStatus.BAD_REQUEST, "评分必须为1到5");
        }
        String content = trimToNull(request.content());
        if (content != null && content.length() > 500) {
            throw new BizException(HttpStatus.BAD_REQUEST, "评价内容不能超过500字");
        }
        String tags = trimToNull(request.tags());
        if (tags != null && tags.length() > 255) {
            throw new BizException(HttpStatus.BAD_REQUEST, "评价标签不能超过255字");
        }

        Order order = orderMapper.selectById(orderId);
        if (order == null || !order.getCustomerId().equals(customerId)) {
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        if (!OrderStatus.COMPLETED.name().equals(order.getStatus())) {
            throw new BizException(HttpStatus.CONFLICT, "订单未完成，暂不可评价");
        }
        long existing = reviewMapper.selectCount(new LambdaQueryWrapper<DeliveryReview>()
                .eq(DeliveryReview::getOrderId, orderId));
        if (existing > 0) {
            throw new BizException(HttpStatus.CONFLICT, "订单已评价");
        }

        DeliveryWave wave = order.getWaveId() == null ? null : waveMapper.selectById(order.getWaveId());
        DeliveryReview review = new DeliveryReview();
        review.setOrderId(orderId);
        review.setCustomerId(order.getCustomerId());
        review.setVehicleId(wave == null ? null : wave.getVehicleId());
        review.setDriverId(wave == null ? null : wave.getDriverId());
        review.setRating(rating);
        review.setContent(content);
        review.setTags(tags);
        review.setCreatedAt(LocalDateTime.now());
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            // 并发重复提交时，order_id 唯一约束兜底
            throw new BizException(HttpStatus.CONFLICT, "订单已评价");
        }

        // 评价会改变订单详情（review 字段）与评价汇总：
        // 删除订单详情缓存、全部车辆汇总缓存和该车辆汇总缓存
        cacheService.delete(CacheService.orderDetailKey(orderId));
        cacheService.delete(CacheService.reviewSummaryKey(null));
        if (review.getVehicleId() != null) {
            cacheService.delete(CacheService.reviewSummaryKey(review.getVehicleId()));
        }

        return toResponse(review, order,
                customerMapper.selectById(review.getCustomerId()),
                review.getVehicleId() == null ? null : vehicleMapper.selectById(review.getVehicleId()),
                review.getDriverId() == null ? null : employeeMapper.selectById(review.getDriverId()));
    }

    /**
     * 管理端评价分页列表。
     *
     * <p>筛选：车辆精确、评分精确、评价时间范围（endDate 包含当天）。按评价时间倒序。</p>
     */
    @Transactional(readOnly = true)
    public PageResult<ReviewResponse> list(ReviewQuery query) {
        query.normalize();
        if (query.getStartDate() != null && query.getEndDate() != null
                && query.getStartDate().isAfter(query.getEndDate())) {
            throw new BizException(HttpStatus.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        if (query.getRating() != null && (query.getRating() < 1 || query.getRating() > 5)) {
            throw new BizException(HttpStatus.BAD_REQUEST, "评分筛选不合法");
        }

        LambdaQueryWrapper<DeliveryReview> wrapper = new LambdaQueryWrapper<>();
        if (query.getVehicleId() != null) {
            wrapper.eq(DeliveryReview::getVehicleId, query.getVehicleId());
        }
        if (query.getRating() != null) {
            wrapper.eq(DeliveryReview::getRating, query.getRating());
        }
        if (query.getStartDate() != null) {
            wrapper.ge(DeliveryReview::getCreatedAt, query.getStartDate().atStartOfDay());
        }
        if (query.getEndDate() != null) {
            wrapper.lt(DeliveryReview::getCreatedAt, query.getEndDate().plusDays(1).atStartOfDay());
        }
        wrapper.orderByDesc(DeliveryReview::getCreatedAt).orderByDesc(DeliveryReview::getId);

        Page<DeliveryReview> page = reviewMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        List<DeliveryReview> records = page.getRecords();
        Map<Long, Order> orders = orders(records);
        Map<Long, Customer> customers = customers(records);
        Map<Long, Vehicle> vehicles = vehicles(records);
        Map<Long, Employee> drivers = drivers(records);

        List<ReviewResponse> rows = records.stream()
                .map(review -> toResponse(review,
                        orders.get(review.getOrderId()),
                        customers.get(review.getCustomerId()),
                        review.getVehicleId() == null ? null : vehicles.get(review.getVehicleId()),
                        review.getDriverId() == null ? null : drivers.get(review.getDriverId())))
                .toList();
        return new PageResult<>(query.getPage(), query.getSize(), page.getTotal(), rows);
    }

    /**
     * 评价汇总：平均分、评价数、1–5 星分布。vehicleId 为空时统计全部评价。
     */
    @Transactional(readOnly = true)
    public ReviewSummaryResponse summary(Long vehicleId) {
        // 先读 Redis 缓存（key: review:summary:vehicle:{vehicleId} 或 all），命中直接返回；
        // Redis 不可用时 get 返回未命中，自动降级查库
        String cacheKey = CacheService.reviewSummaryKey(vehicleId);
        CacheService.CacheResult<ReviewSummaryResponse> cached =
                cacheService.get(cacheKey, ReviewSummaryResponse.class);
        if (cached.hit() && cached.value() != null) {
            return cached.value();
        }

        LambdaQueryWrapper<DeliveryReview> wrapper = new LambdaQueryWrapper<>();
        if (vehicleId != null) {
            wrapper.eq(DeliveryReview::getVehicleId, vehicleId);
        }
        List<DeliveryReview> reviews = reviewMapper.selectList(wrapper);

        long total = reviews.size();
        long sum = 0;
        Map<String, Long> distribution = new LinkedHashMap<>();
        for (int star = 1; star <= 5; star++) {
            distribution.put(String.valueOf(star), 0L);
        }
        for (DeliveryReview review : reviews) {
            int rating = review.getRating() == null ? 0 : review.getRating();
            sum += rating;
            String key = String.valueOf(rating);
            if (distribution.containsKey(key)) {
                distribution.put(key, distribution.get(key) + 1);
            }
        }

        BigDecimal average = total == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        ReviewSummaryResponse result = new ReviewSummaryResponse(vehicleId, total, average, distribution);
        // 查库结果写入评价汇总缓存（TTL 10 分钟）
        cacheService.set(cacheKey, result, CacheService.REVIEW_SUMMARY_TTL);
        return result;
    }

    // ------------------------------------------------------------ 组装

    private ReviewResponse toResponse(DeliveryReview review, Order order, Customer customer,
                                      Vehicle vehicle, Employee driver) {
        return new ReviewResponse(
                review.getId(),
                review.getOrderId(),
                order == null ? null : order.getOrderNo(),
                review.getCustomerId(),
                customer == null ? null : customer.getName(),
                review.getVehicleId(),
                vehicle == null ? null : vehicle.getPlateNumber(),
                review.getDriverId(),
                driver == null ? null : driver.getName(),
                review.getRating(),
                review.getContent(),
                review.getTags(),
                review.getCreatedAt());
    }

    private Map<Long, Order> orders(List<DeliveryReview> reviews) {
        List<Long> ids = reviews.stream().map(DeliveryReview::getOrderId)
                .filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return orderMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Order::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, Customer> customers(List<DeliveryReview> reviews) {
        List<Long> ids = reviews.stream().map(DeliveryReview::getCustomerId)
                .filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return customerMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Customer::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, Vehicle> vehicles(List<DeliveryReview> reviews) {
        List<Long> ids = reviews.stream().map(DeliveryReview::getVehicleId)
                .filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return vehicleMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Vehicle::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, Employee> drivers(List<DeliveryReview> reviews) {
        List<Long> ids = reviews.stream().map(DeliveryReview::getDriverId)
                .filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return employeeMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity(), (a, b) -> a));
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    // ------------------------------------------------------------ 内嵌请求/响应类型

    /**
     * 小程序评价请求。
     *
     * @param rating  评分，1–5 星，必填
     * @param content 文字评价内容，可空，最长 500 字
     * @param tags    评价标签，逗号分隔（如：准时,态度好），可空，最长 255 字
     */
    public record ReviewRequest(Integer rating, String content, String tags) {
    }

    /**
     * 评价响应视图，包含订单号、商户名称、车牌号、司机姓名等冗余展示字段。
     */
    public record ReviewResponse(
            Long id,
            Long orderId,
            String orderNo,
            Long customerId,
            String customerName,
            Long vehicleId,
            String plateNumber,
            Long driverId,
            String driverName,
            Integer rating,
            String content,
            String tags,
            LocalDateTime createdAt) {
    }

    /**
     * 管理端评价列表筛选条件。
     */
    public static class ReviewQuery extends PageQuery {

        /** 车辆 ID，精确匹配 */
        private Long vehicleId;

        /** 评分，精确匹配（1–5） */
        private Integer rating;

        /** 评价日期开始，yyyy-MM-dd */
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate startDate;

        /** 评价日期结束，yyyy-MM-dd，包含当天 */
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate endDate;

        public Long getVehicleId() {
            return vehicleId;
        }

        public void setVehicleId(Long vehicleId) {
            this.vehicleId = vehicleId;
        }

        public Integer getRating() {
            return rating;
        }

        public void setRating(Integer rating) {
            this.rating = rating;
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

    /**
     * 评价汇总响应。
     *
     * @param vehicleId     车辆 ID，null 表示全部车辆
     * @param totalCount    评价总数
     * @param averageRating 平均评分（两位小数），无评价时为 0.00
     * @param distribution  星级分布，key 为 "1"~"5"
     */
    public record ReviewSummaryResponse(
            Long vehicleId,
            long totalCount,
            BigDecimal averageRating,
            Map<String, Long> distribution) {
    }
}
