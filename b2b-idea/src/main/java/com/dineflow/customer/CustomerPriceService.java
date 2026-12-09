package com.dineflow.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.enums.AuditAction;
import com.dineflow.customer.dto.PriceBatchRequest;
import com.dineflow.customer.dto.PriceRequest;
import com.dineflow.customer.dto.PriceResponse;
import com.dineflow.customer.entity.CustomerPrice;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.customer.mapper.CustomerPriceMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.mapper.ProductCategoryMapper;
import com.dineflow.product.mapper.ProductMapper;
import com.dineflow.security.LoginUser;
import com.dineflow.system.AuditService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CustomerPriceService {

    private static final String ENTITY = "customer_price";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final CustomerPriceMapper priceMapper;
    private final CustomerMapper customerMapper;
    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<PriceResponse> list(Long customerId) {
        requireCustomer(customerId);
        List<CustomerPrice> prices = priceMapper.selectList(new LambdaQueryWrapper<CustomerPrice>()
                .eq(CustomerPrice::getCustomerId, customerId)
                .orderByAsc(CustomerPrice::getProductId));
        return toResponses(prices);
    }

    @Transactional
    public PriceResponse upsert(Long customerId, PriceRequest request, LoginUser current) {
        requireCustomer(customerId);
        if (request.productId() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品不能为空");
        }
        BigDecimal price = requirePrice(request.price());
        String reason = requireReason(request.reason());
        Product product = productMapper.selectById(request.productId());
        if (product == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品不存在");
        }

        CustomerPrice existing = priceMapper.selectOne(new LambdaQueryWrapper<CustomerPrice>()
                .eq(CustomerPrice::getCustomerId, customerId)
                .eq(CustomerPrice::getProductId, request.productId()));
        String beforeJson = existing == null ? null : priceJson(existing);
        CustomerPrice saved;
        if (existing == null) {
            saved = new CustomerPrice();
            saved.setCustomerId(customerId);
            saved.setProductId(request.productId());
            saved.setPrice(price);
            saved.setCreatedAt(LocalDateTime.now());
            priceMapper.insert(saved);
        } else {
            existing.setPrice(price);
            priceMapper.updateById(existing);
            saved = existing;
        }
        auditService.log(current.userId(), AuditAction.PRICE_UPDATE.name(), ENTITY, customerId,
                beforeJson, priceJson(saved), reason);
        return PriceResponse.from(saved, product);
    }

    @Transactional
    public List<PriceResponse> batch(Long customerId, PriceBatchRequest request, LoginUser current) {
        requireCustomer(customerId);
        String reason = requireReason(request.reason());
        String mode = request.mode() == null || request.mode().isBlank()
                ? null
                : request.mode().trim().toUpperCase(Locale.ROOT);
        if (mode == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "批量调价方式不能为空");
        }

        List<CustomerPrice> affected;
        if ("PERCENT".equals(mode)) {
            if (request.percent() == null) {
                throw new BizException(HttpStatus.BAD_REQUEST, "百分比不能为空");
            }
            BigDecimal factor = BigDecimal.ONE.add(
                    request.percent().divide(HUNDRED, 6, RoundingMode.HALF_UP));
            affected = priceMapper.selectList(new LambdaQueryWrapper<CustomerPrice>()
                    .eq(CustomerPrice::getCustomerId, customerId)
                    .orderByAsc(CustomerPrice::getProductId));
            String beforeJson = pricesJson(affected);
            for (CustomerPrice price : affected) {
                price.setPrice(price.getPrice().multiply(factor).setScale(2, RoundingMode.HALF_UP));
                priceMapper.updateById(price);
            }
            auditService.log(current.userId(), AuditAction.PRICE_UPDATE.name(), ENTITY, customerId,
                    beforeJson, pricesJson(affected), reason);
        } else if ("CATEGORY".equals(mode)) {
            if (request.categoryId() == null) {
                throw new BizException(HttpStatus.BAD_REQUEST, "分类不能为空");
            }
            if (categoryMapper.selectById(request.categoryId()) == null) {
                throw new BizException(HttpStatus.BAD_REQUEST, "分类不存在");
            }
            Map<Long, BigDecimal> basePrices = productMapper.selectList(
                            new LambdaQueryWrapper<Product>()
                                    .eq(Product::getCategoryId, request.categoryId()))
                    .stream()
                    .collect(Collectors.toMap(Product::getId, Product::getBasePrice,
                            (first, second) -> first));
            affected = basePrices.isEmpty()
                    ? List.of()
                    : priceMapper.selectList(new LambdaQueryWrapper<CustomerPrice>()
                            .eq(CustomerPrice::getCustomerId, customerId)
                            .in(CustomerPrice::getProductId, basePrices.keySet())
                            .orderByAsc(CustomerPrice::getProductId));
            String beforeJson = pricesJson(affected);
            for (CustomerPrice price : affected) {
                price.setPrice(basePrices.get(price.getProductId()).setScale(2, RoundingMode.HALF_UP));
                priceMapper.updateById(price);
            }
            auditService.log(current.userId(), AuditAction.PRICE_UPDATE.name(), ENTITY, customerId,
                    beforeJson, pricesJson(affected), reason);
        } else {
            throw new BizException(HttpStatus.BAD_REQUEST, "批量调价方式不合法");
        }
        return list(customerId);
    }

    @Transactional
    public void clear(Long customerId, Long productId, String reason, LoginUser current) {
        requireCustomer(customerId);
        // Every price change, including a no-op clear, requires an operator-supplied reason.
        String normalizedReason = requireReason(reason);
        LambdaQueryWrapper<CustomerPrice> wrapper = new LambdaQueryWrapper<CustomerPrice>()
                .eq(CustomerPrice::getCustomerId, customerId)
                .eq(productId != null, CustomerPrice::getProductId, productId);
        List<CustomerPrice> prices = priceMapper.selectList(wrapper);
        String beforeJson = pricesJson(prices);
        if (!prices.isEmpty()) {
            priceMapper.delete(wrapper);
        }
        auditService.log(current.userId(), AuditAction.PRICE_UPDATE.name(), ENTITY, customerId,
                beforeJson, "[]", normalizedReason);
    }

    private List<PriceResponse> toResponses(List<CustomerPrice> prices) {
        if (prices.isEmpty()) {
            return List.of();
        }
        List<Long> productIds = prices.stream().map(CustomerPrice::getProductId).distinct().toList();
        Map<Long, Product> products = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, product -> product, (first, second) -> first));
        return prices.stream()
                .map(price -> PriceResponse.from(price, products.get(price.getProductId())))
                .toList();
    }

    private void requireCustomer(Long customerId) {
        if (customerId == null || customerMapper.selectById(customerId) == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "客户不存在");
        }
    }

    private BigDecimal requirePrice(BigDecimal price) {
        if (price == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "价格不能为空");
        }
        if (price.signum() < 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, "价格不能为负数");
        }
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    private String requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "调价原因不能为空");
        }
        return reason.trim();
    }

    private String priceJson(CustomerPrice price) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("productId", price.getProductId());
        row.put("price", price.getPrice());
        return toJson(row);
    }

    private String pricesJson(List<CustomerPrice> prices) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (CustomerPrice price : prices) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("productId", price.getProductId());
            row.put("price", price.getPrice());
            rows.add(row);
        }
        return toJson(rows);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("序列化审计数据失败", ex);
        }
    }
}
