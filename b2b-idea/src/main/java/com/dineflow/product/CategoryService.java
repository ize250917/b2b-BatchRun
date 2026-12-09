/**
 * 文件：CategoryService.java
 * 模块：product（商品/库存管理）
 * 作用：商品分类的业务逻辑，负责分类的查询、新增、修改、启停与删除，并维护分类与商品的关联约束。
 * 主要内容：
 *   - list：查询全部分类并统计各分类下的商品数；
 *   - create：新建分类；
 *   - update：更新分类；
 *   - updateStatus：启用/停用分类；
 *   - delete：删除分类；
 *   - 私有校验方法：父分类校验、状态解析、停用约束等。
 * 依赖：ProductCategoryMapper、ProductMapper、BizException。
 * 被谁使用：CategoryController。
 */
package com.dineflow.product;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.product.dto.CategoryRequest;
import com.dineflow.product.dto.CategoryResponse;
import com.dineflow.product.entity.Product;
import com.dineflow.product.entity.ProductCategory;
import com.dineflow.product.mapper.ProductCategoryMapper;
import com.dineflow.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final ProductCategoryMapper categoryMapper;
    private final ProductMapper productMapper;

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        Map<Long, Long> counts = productMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(Product::getCategoryId, Collectors.counting()));
        List<ProductCategory> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .orderByAsc(ProductCategory::getSort)
                        .orderByAsc(ProductCategory::getId));
        return categories.stream()
                .map(category -> CategoryResponse.from(category,
                        counts.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = requireText(request.name(), "分类名称不能为空");
        validateParent(request.parentId());

        ProductCategory category = new ProductCategory();
        category.setName(name);
        category.setParentId(request.parentId());
        category.setSort(request.sort() == null ? 0 : request.sort());
        category.setStatus(request.status() == null || request.status().isBlank()
                ? UserStatus.ENABLED.name()
                : parseStatus(request.status()).name());
        category.setCreatedAt(LocalDateTime.now());
        categoryMapper.insert(category);
        return CategoryResponse.from(category, 0L);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        ProductCategory category = requireCategory(id);
        if (request.name() != null) {
            category.setName(requireText(request.name(), "分类名称不能为空"));
        }
        if (request.parentId() != null) {
            validateParent(request.parentId());
            category.setParentId(request.parentId());
        }
        if (request.sort() != null) {
            category.setSort(request.sort());
        }
        if (request.status() != null && !request.status().isBlank()) {
            UserStatus status = parseStatus(request.status());
            ensureDisableAllowed(category.getId(), status.name());
            category.setStatus(status.name());
        }
        categoryMapper.updateById(category);
        return CategoryResponse.from(category, productCount(category.getId()));
    }

    @Transactional
    public CategoryResponse updateStatus(Long id, String status) {
        ProductCategory category = requireCategory(id);
        UserStatus parsed = parseStatus(status);
        ensureDisableAllowed(category.getId(), parsed.name());
        category.setStatus(parsed.name());
        categoryMapper.updateById(category);
        return CategoryResponse.from(category, productCount(category.getId()));
    }

    @Transactional
    public void delete(Long id) {
        ProductCategory category = requireCategory(id);
        long products = productCount(category.getId());
        if (products > 0) {
            throw new BizException(HttpStatus.CONFLICT, "分类下存在商品，无法删除");
        }
        categoryMapper.deleteById(category.getId());
    }

    private void ensureDisableAllowed(Long categoryId, String targetStatus) {
        if (UserStatus.DISABLED.name().equals(targetStatus) && productCount(categoryId) > 0) {
            throw new BizException(HttpStatus.CONFLICT, "分类下存在商品，无法停用");
        }
    }

    private long productCount(Long categoryId) {
        Long count = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getCategoryId, categoryId));
        return count == null ? 0L : count;
    }

    private ProductCategory requireCategory(Long id) {
        ProductCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "分类不存在");
        }
        return category;
    }

    private void validateParent(Long parentId) {
        if (parentId != null && categoryMapper.selectById(parentId) == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "父分类不存在");
        }
    }

    private UserStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "状态不能为空");
        }
        try {
            return UserStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "状态不合法");
        }
    }

    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }
}
