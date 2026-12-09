package com.dineflow.mobile;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dineflow.common.BizException;
import com.dineflow.common.PageResult;
import com.dineflow.common.enums.ProductStatus;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.customer.entity.CustomerPrice;
import com.dineflow.customer.mapper.CustomerPriceMapper;
import com.dineflow.mobile.dto.MobileProductQuery;
import com.dineflow.mobile.dto.MobileProductResponse;
import com.dineflow.product.dto.CategoryResponse;
import com.dineflow.product.entity.Product;
import com.dineflow.product.entity.ProductCategory;
import com.dineflow.product.mapper.ProductCategoryMapper;
import com.dineflow.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 小程序商品浏览：只返回上架商品和启用分类，价格按当前商户专属价优先。
 */
@Service
@RequiredArgsConstructor
public class MobileCatalogService {

    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final CustomerPriceMapper customerPriceMapper;

    @Transactional(readOnly = true)
    public List<CategoryResponse> categories() {
        List<ProductCategory> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getStatus, UserStatus.ENABLED.name())
                        .orderByAsc(ProductCategory::getSort)
                        .orderByAsc(ProductCategory::getId));
        Map<Long, Long> counts = productMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(Product::getCategoryId, Collectors.counting()));
        return categories.stream()
                .map(category -> CategoryResponse.from(category,
                        counts.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResult<MobileProductResponse> products(MobileProductQuery query, Long customerId) {
        query.normalize();
        String keyword = query.getKeyword() == null || query.getKeyword().isBlank()
                ? null : query.getKeyword().trim();
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, ProductStatus.ON_SALE.name())
                .eq(query.getCategoryId() != null, Product::getCategoryId, query.getCategoryId())
                .and(keyword != null, nested -> nested
                        .like(Product::getName, keyword)
                        .or().like(Product::getBarcode, keyword))
                .orderByAsc(Product::getId);

        Page<Product> page = productMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> categoryNames = categoryNames();
        Map<Long, BigDecimal> prices = customerPrices(customerId,
                page.getRecords().stream().map(Product::getId).toList());

        List<MobileProductResponse> records = page.getRecords().stream()
                .map(product -> MobileProductResponse.from(product,
                        categoryNames.get(product.getCategoryId()),
                        priceOf(product, prices)))
                .toList();
        return new PageResult<>(query.getPage(), query.getSize(), page.getTotal(), records);
    }

    @Transactional(readOnly = true)
    public MobileProductResponse detail(Long id, Long customerId) {
        Product product = productMapper.selectById(id);
        if (product == null || !ProductStatus.ON_SALE.name().equals(product.getStatus())) {
            throw new BizException(HttpStatus.NOT_FOUND, "商品不存在或已下架");
        }
        ProductCategory category = product.getCategoryId() == null
                ? null : categoryMapper.selectById(product.getCategoryId());
        Map<Long, BigDecimal> prices = customerPrices(customerId, List.of(product.getId()));
        return MobileProductResponse.from(product,
                category == null ? null : category.getName(),
                priceOf(product, prices));
    }

    private Map<Long, String> categoryNames() {
        return categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(ProductCategory::getId, ProductCategory::getName,
                        (first, second) -> first));
    }

    private Map<Long, BigDecimal> customerPrices(Long customerId, List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return customerPriceMapper.selectList(new LambdaQueryWrapper<CustomerPrice>()
                        .eq(CustomerPrice::getCustomerId, customerId)
                        .in(CustomerPrice::getProductId, productIds))
                .stream()
                .collect(Collectors.toMap(CustomerPrice::getProductId, CustomerPrice::getPrice,
                        (first, second) -> first));
    }

    private BigDecimal priceOf(Product product, Map<Long, BigDecimal> prices) {
        BigDecimal price = prices.get(product.getId());
        if (price == null) {
            price = product.getBasePrice();
        }
        return price == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : price.setScale(2, RoundingMode.HALF_UP);
    }
}
