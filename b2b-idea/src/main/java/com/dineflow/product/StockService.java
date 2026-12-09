/**
 * 文件：StockService.java
 * 模块：product（商品/库存管理）
 * 作用：库存的业务逻辑，提供原子库存调整与库存流水分页查询，保证库存不为负并写入流水与审计。
 * 主要内容：
 *   - adjust：原子增减库存并写 stock_log 与审计；
 *   - query：分页查询库存流水；
 *   - 私有方法：商品/操作人名称批量装配、时间解析等。
 * 依赖：ProductMapper、StockLogMapper、EmployeeMapper、AuditService、BizException。
 * 被谁使用：ProductStockController、StockLogController。
 */
package com.dineflow.product;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dineflow.common.BizException;
import com.dineflow.common.PageResult;
import com.dineflow.common.enums.AuditAction;
import com.dineflow.common.enums.StockChangeType;
import com.dineflow.product.dto.StockLogQuery;
import com.dineflow.product.dto.StockLogResponse;
import com.dineflow.product.entity.Product;
import com.dineflow.product.entity.StockLog;
import com.dineflow.product.mapper.ProductMapper;
import com.dineflow.product.mapper.StockLogMapper;
import com.dineflow.system.AuditService;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StockService {

    private static final String ENTITY = "product";

    private final ProductMapper productMapper;
    private final StockLogMapper stockLogMapper;
    private final EmployeeMapper employeeMapper;
    private final AuditService auditService;

    /**
     * Applies one stock adjustment atomically and records both a {@code stock_log} row and a
     * {@code STOCK_ADJUST} audit row. The conditional UPDATE guarantees the stock never drops
     * below zero; a zero affected-row count surfaces as HTTP 409 {@code 库存不足}.
     *
     * <p>Payment/cancellation flows reuse this method and pass {@code relatedNo=orderNo}.
     *
     * @return the stock value after the adjustment
     */
    @Transactional
    public int adjust(Long productId, int delta, String reason, Long operatorId, String relatedNo) {
        if (productId == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品不能为空");
        }
        String normalizedReason = reason == null ? null : reason.trim();
        if (normalizedReason == null || normalizedReason.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "调整原因不能为空");
        }

        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "商品不存在");
        }

        int updated = productMapper.updateStock(productId, delta);
        if (updated == 0) {
            throw new BizException(HttpStatus.CONFLICT, "库存不足");
        }

        // The UPDATE is atomic, so this read returns the freshly updated stock and
        // afterStock - delta is exactly the value our statement saw before it ran.
        Product current = productMapper.selectById(productId);
        int afterStock = current == null ? product.getStock() + delta : current.getStock();
        int beforeStock = afterStock - delta;

        StockLog stockLog = new StockLog();
        stockLog.setProductId(productId);
        stockLog.setBeforeStock(beforeStock);
        stockLog.setAfterStock(afterStock);
        stockLog.setDelta(delta);
        stockLog.setType(StockChangeType.ADJUST.name());
        stockLog.setReason(normalizedReason);
        stockLog.setRelatedNo(trimToNull(relatedNo));
        stockLog.setOperatorId(operatorId);
        stockLog.setCreatedAt(LocalDateTime.now());
        stockLogMapper.insert(stockLog);

        auditService.log(operatorId, AuditAction.STOCK_ADJUST.name(), ENTITY, productId,
                "{\"stock\":" + beforeStock + "}", "{\"stock\":" + afterStock + "}",
                normalizedReason);
        return afterStock;
    }

    /**
     * Paginated stock movement list, newest first. Filters by product, change type and an
     * inclusive time range.
     */
    @Transactional(readOnly = true)
    public PageResult<StockLogResponse> query(StockLogQuery query) {
        query.normalize();
        LocalDateTime from = parseFrom(query.getFrom());
        LocalDateTime to = parseTo(query.getTo());
        String type = upperOrNull(query.getType());

        LambdaQueryWrapper<StockLog> wrapper = new LambdaQueryWrapper<StockLog>()
                .eq(query.getProductId() != null, StockLog::getProductId, query.getProductId())
                .eq(type != null, StockLog::getType, type)
                .ge(from != null, StockLog::getCreatedAt, from)
                .le(to != null, StockLog::getCreatedAt, to)
                .orderByDesc(StockLog::getCreatedAt)
                .orderByDesc(StockLog::getId);

        Page<StockLog> page = stockLogMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> productNames = productNames(page.getRecords());
        Map<Long, String> operatorNames = operatorNames(page.getRecords());
        List<StockLogResponse> records = page.getRecords().stream()
                .map(log -> StockLogResponse.from(log, productNames.get(log.getProductId()),
                        operatorNames.get(log.getOperatorId())))
                .toList();
        return new PageResult<>(query.getPage(), query.getSize(), page.getTotal(), records);
    }

    private Map<Long, String> productNames(List<StockLog> logs) {
        Set<Long> ids = idsOf(logs, StockLog::getProductId);
        if (ids.isEmpty()) {
            return Map.of();
        }
        return productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Product::getName, (first, second) -> first));
    }

    private Map<Long, String> operatorNames(List<StockLog> logs) {
        Set<Long> ids = idsOf(logs, StockLog::getOperatorId);
        if (ids.isEmpty()) {
            return Map.of();
        }
        return employeeMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getName, (first, second) -> first));
    }

    private Set<Long> idsOf(List<StockLog> logs, Function<StockLog, Long> extractor) {
        return logs.stream()
                .map(extractor)
                .filter(id -> id != null)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private LocalDateTime parseFrom(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return text.length() == 10
                    ? LocalDate.parse(text).atStartOfDay()
                    : LocalDateTime.parse(text.replace(' ', 'T'));
        } catch (DateTimeParseException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "时间格式不正确");
        }
    }

    private LocalDateTime parseTo(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return text.length() == 10
                    ? LocalDate.parse(text).atTime(LocalTime.MAX)
                    : LocalDateTime.parse(text.replace(' ', 'T'));
        } catch (DateTimeParseException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "时间格式不正确");
        }
    }

    private String upperOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
