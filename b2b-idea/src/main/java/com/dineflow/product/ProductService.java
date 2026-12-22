/**
 * 文件：ProductService.java
 * 模块：product（商品/库存管理）
 * 作用：商品的业务逻辑，负责商品的分页查询、详情、新增、修改、上下架、复制与批量改价/分类/状态，
 *       并落实订购约束校验与审计日志写入。
 * 主要内容：
 *   - list / detail / lowStock：商品查询；
 *   - create / update / updateStatus：商品维护；
 *   - copy：复制商品；
 *   - batch：批量改价/改分类/上下架；
 *   - 私有校验方法：字段校验、分类校验、状态解析等。
 * 依赖：ProductMapper、ProductCategoryMapper、AuditService、ObjectMapper、BizException。
 * 被谁使用：ProductController、ProductStockController。
 */
package com.dineflow.product;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dineflow.common.BizException;
import com.dineflow.common.PageResult;
import com.dineflow.common.enums.AuditAction;
import com.dineflow.common.enums.ProductStatus;
import com.dineflow.product.dto.ProductQuery;
import com.dineflow.product.dto.ProductRequest;
import com.dineflow.product.dto.ProductResponse;
import com.dineflow.product.entity.Product;
import com.dineflow.product.entity.ProductCategory;
import com.dineflow.product.mapper.ProductCategoryMapper;
import com.dineflow.product.mapper.ProductMapper;
import com.dineflow.security.LoginUser;
import com.dineflow.system.AuditService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private static final String ENTITY = "product";
    private static final String COPY_NAME_SUFFIX = "（副本）";
    private static final String COPY_BARCODE_SUFFIX = "-COPY";

    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public PageResult<ProductResponse> list(ProductQuery query) {
        query.normalize();
        String keyword = trimToNull(query.getKeyword());
        String status = upperOrNull(query.getStatus());
        boolean lowStock = Boolean.TRUE.equals(query.getLowStock());

        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .and(keyword != null, nested -> nested
                        .like(Product::getName, keyword)
                        .or().like(Product::getBarcode, keyword))
                .eq(query.getCategoryId() != null, Product::getCategoryId, query.getCategoryId())
                .eq(status != null, Product::getStatus, status)
                .apply(lowStock, "stock <= warning_threshold")
                .orderByAsc(Product::getId);

        Page<Product> page = productMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> categoryNames = categoryNames();
        List<ProductResponse> records = page.getRecords().stream()
                .map(product -> ProductResponse.from(product,
                        categoryNames.get(product.getCategoryId())))
                .toList();
        return new PageResult<>(query.getPage(), query.getSize(), page.getTotal(), records);
    }

    @Transactional(readOnly = true)
    public ProductResponse detail(Long id) {
        return toResponse(requireProduct(id));
    }

    /**
     * Products whose stock is at or below their warning threshold, mirroring the
     * {@code lowStock=true} list filter; ordered by stock then id so the most urgent come first.
     */
    @Transactional(readOnly = true)
    public List<ProductResponse> lowStock() {
        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .apply("stock <= warning_threshold")
                .orderByAsc(Product::getStock)
                .orderByAsc(Product::getId));
        Map<Long, String> categoryNames = categoryNames();
        return products.stream()
                .map(product -> ProductResponse.from(product,
                        categoryNames.get(product.getCategoryId())))
                .toList();
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        String name = requireText(request.name(), "商品名称不能为空");
        Long categoryId = requireCategory(request.categoryId());

        Product product = new Product();
        product.setCategoryId(categoryId);
        product.setName(name);
        product.setBarcode(trimToNull(request.barcode()));
        product.setImageUrl(trimToNull(request.imageUrl()));
        product.setUnit(trimToNull(request.unit()));
        product.setSpec(trimToNull(request.spec()));
        product.setConversionRate(request.conversionRate() == null
                ? 1 : requireAtLeastOne(request.conversionRate(), "换算率必须大于等于 1"));
        product.setMinOrderQty(request.minOrderQty() == null
                ? 1 : requireAtLeastOne(request.minOrderQty(), "起订量必须大于等于 1"));
        product.setStepQty(request.stepQty() == null
                ? 1 : requireAtLeastOne(request.stepQty(), "步长必须大于等于 1"));
        product.setBoxWeightKg(request.boxWeightKg() == null
                ? zero() : requireNonNegative(request.boxWeightKg(), "重量不能为负数"));
        product.setBoxVolumeM3(request.boxVolumeM3() == null
                ? BigDecimal.ZERO : requireNonNegative(request.boxVolumeM3(), "体积不能为负数"));
        product.setBasePrice(request.basePrice() == null
                ? zero() : requireNonNegative(request.basePrice(), "价格不能为负数"));
        // 创建时的初始库存不属于库存调整；后续库存变更必须通过
        // POST /api/admin/products/{id}/stock-adjust 接口进行，以便记录 stock_log / 审计日志。
        product.setStock(request.stock() == null
                ? 0 : requireNonNegative(request.stock(), "库存不能为负数"));
        product.setWarningThreshold(request.warningThreshold() == null
                ? 0 : requireNonNegative(request.warningThreshold(), "预警阈值不能为负数"));
        product.setStatus(request.status() == null || request.status().isBlank()
                ? ProductStatus.ON_SALE.name()
                : parseStatus(request.status()).name());
        product.setCreatedAt(LocalDateTime.now());
        product.setEquivalentFactor(request.equivalentFactor() == null
                ? BigDecimal.ONE : requirePositive(request.equivalentFactor(), "当量系数必须大于 0"));
        productMapper.insert(product);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = requireProduct(id);
        if (request.categoryId() != null) {
            product.setCategoryId(requireCategory(request.categoryId()));
        }
        if (request.name() != null) {
            product.setName(requireText(request.name(), "商品名称不能为空"));
        }
        if (request.barcode() != null) {
            product.setBarcode(trimToNull(request.barcode()));
        }
        if (request.imageUrl() != null) {
            product.setImageUrl(trimToNull(request.imageUrl()));
        }
        if (request.unit() != null) {
            product.setUnit(trimToNull(request.unit()));
        }
        if (request.spec() != null) {
            product.setSpec(trimToNull(request.spec()));
        }
        if (request.conversionRate() != null) {
            product.setConversionRate(requireAtLeastOne(request.conversionRate(), "换算率必须大于等于 1"));
        }
        if (request.minOrderQty() != null) {
            product.setMinOrderQty(requireAtLeastOne(request.minOrderQty(), "起订量必须大于等于 1"));
        }
        if (request.stepQty() != null) {
            product.setStepQty(requireAtLeastOne(request.stepQty(), "步长必须大于等于 1"));
        }
        if (request.boxWeightKg() != null) {
            product.setBoxWeightKg(requireNonNegative(request.boxWeightKg(), "重量不能为负数"));
        }
        if (request.boxVolumeM3() != null) {
            product.setBoxVolumeM3(requireNonNegative(request.boxVolumeM3(), "体积不能为负数"));
        }
        if (request.basePrice() != null) {
            product.setBasePrice(requireNonNegative(request.basePrice(), "价格不能为负数"));
        }
        if (request.stock() != null) {
            // Inventory must flow through the dedicated adjustment endpoint so that a
            // stock_log row and STOCK_ADJUST audit entry are always written.
            throw new BizException(HttpStatus.BAD_REQUEST, "库存请通过库存调整接口修改");
        }
        if (request.warningThreshold() != null) {
            product.setWarningThreshold(requireNonNegative(request.warningThreshold(), "预警阈值不能为负数"));
        }
        if (request.status() != null && !request.status().isBlank()) {
            product.setStatus(parseStatus(request.status()).name());
        }
        if (request.equivalentFactor() != null) {
            product.setEquivalentFactor(requirePositive(request.equivalentFactor(), "当量系数必须大于 0"));
        }

        productMapper.updateById(product);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse updateStatus(Long id, String status) {
        Product product = requireProduct(id);
        product.setStatus(parseStatus(status).name());
        productMapper.updateById(product);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse copy(Long id) {
        Product source = requireProduct(id);
        Product copy = new Product();
        copy.setCategoryId(source.getCategoryId());
        copy.setName(source.getName() + COPY_NAME_SUFFIX);
        copy.setBarcode(appendBarcodeSuffix(source.getBarcode()));
        copy.setImageUrl(source.getImageUrl());
        copy.setUnit(source.getUnit());
        copy.setSpec(source.getSpec());
        copy.setConversionRate(source.getConversionRate());
        copy.setMinOrderQty(source.getMinOrderQty());
        copy.setStepQty(source.getStepQty());
        copy.setBoxWeightKg(source.getBoxWeightKg());
        copy.setBoxVolumeM3(source.getBoxVolumeM3());
        copy.setBasePrice(source.getBasePrice());
        copy.setStock(0);
        copy.setWarningThreshold(source.getWarningThreshold());
        copy.setStatus(source.getStatus());
        copy.setCreatedAt(LocalDateTime.now());
        copy.setEquivalentFactor(source.getEquivalentFactor());
        productMapper.insert(copy);
        return toResponse(copy);
    }

    /**
     * Applies one bulk change (price/category/status) to every selected product and writes one
     * {@code PRODUCT_BATCH} audit row per affected product.
     */
    @Transactional
    public List<ProductResponse> batch(List<Long> ids, String action, JsonNode value, LoginUser current) {
        if (ids == null || ids.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择商品");
        }
        String normalizedAction = upperOrNull(action);
        if (normalizedAction == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "批量操作类型不能为空");
        }

        List<Product> products = ids.stream()
                .distinct()
                .map(this::requireProduct)
                .toList();

        for (Product product : products) {
            String beforeJson = productJson(product);
            String reason;
            switch (normalizedAction) {
                case "PRICE" -> {
                    BigDecimal price = requireBatchPrice(value);
                    product.setBasePrice(price);
                    reason = "批量改价";
                }
                case "CATEGORY" -> {
                    Long categoryId = requireBatchCategory(value);
                    product.setCategoryId(categoryId);
                    reason = "批量改分类";
                }
                case "STATUS" -> {
                    product.setStatus(requireBatchStatus(value).name());
                    reason = "批量上下架";
                }
                default -> throw new BizException(HttpStatus.BAD_REQUEST, "批量操作类型不合法");
            }
            productMapper.updateById(product);
            auditService.log(current == null ? null : current.userId(),
                    AuditAction.PRODUCT_BATCH.name(), ENTITY, product.getId(),
                    beforeJson, productJson(product), reason);
        }
        Map<Long, String> categoryNames = categoryNames();
        return products.stream()
                .map(product -> ProductResponse.from(product,
                        categoryNames.get(product.getCategoryId())))
                .toList();
    }

    private BigDecimal requireBatchPrice(JsonNode value) {
        if (value == null || value.isNull()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "价格不能为空");
        }
        BigDecimal price;
        if (value.isNumber()) {
            price = value.decimalValue();
        } else if (value.isTextual() && !value.asText().isBlank()) {
            try {
                price = new BigDecimal(value.asText().trim());
            } catch (NumberFormatException ex) {
                throw new BizException(HttpStatus.BAD_REQUEST, "价格格式不正确");
            }
        } else {
            throw new BizException(HttpStatus.BAD_REQUEST, "价格不能为空");
        }
        return requireNonNegative(price, "价格不能为负数").setScale(2, RoundingMode.HALF_UP);
    }

    private Long requireBatchCategory(JsonNode value) {
        if (value == null || value.isNull() || !(value.isNumber() || value.isTextual())) {
            throw new BizException(HttpStatus.BAD_REQUEST, "分类不能为空");
        }
        long categoryId = value.asLong();
        return requireCategory(categoryId);
    }

    private ProductStatus requireBatchStatus(JsonNode value) {
        if (value == null || value.isNull()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "状态不能为空");
        }
        return parseStatus(value.asText());
    }

    private String productJson(Product product) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", product.getId());
        row.put("basePrice", product.getBasePrice());
        row.put("categoryId", product.getCategoryId());
        row.put("status", product.getStatus());
        try {
            return objectMapper.writeValueAsString(row);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("序列化审计数据失败", ex);
        }
    }

    private ProductResponse toResponse(Product product) {
        ProductCategory category = product.getCategoryId() == null
                ? null : categoryMapper.selectById(product.getCategoryId());
        return ProductResponse.from(product, category == null ? null : category.getName());
    }

    private Map<Long, String> categoryNames() {
        return categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(ProductCategory::getId, ProductCategory::getName,
                        (first, second) -> first));
    }

    private Product requireProduct(Long id) {
        Product product = id == null ? null : productMapper.selectById(id);
        if (product == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "商品不存在");
        }
        return product;
    }

    private Long requireCategory(Long categoryId) {
        if (categoryId == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "分类不能为空");
        }
        if (categoryMapper.selectById(categoryId) == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "分类不存在");
        }
        return categoryId;
    }

    private ProductStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "状态不能为空");
        }
        try {
            return ProductStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "状态不合法");
        }
    }

    private int requireAtLeastOne(Integer value, String message) {
        if (value == null || value < 1) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value;
    }

    private int requireNonNegative(Integer value, String message) {
        if (value == null || value < 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value;
    }

    private BigDecimal requireNonNegative(BigDecimal value, String message) {
        if (value == null || value.signum() < 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value;
    }

    private BigDecimal requirePositive(BigDecimal value, String message) {
        if (value == null || value.signum() <= 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value;
    }


    private String appendBarcodeSuffix(String barcode) {
        return barcode == null || barcode.isBlank() ? null : barcode + COPY_BARCODE_SUFFIX;
    }

    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String upperOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}
