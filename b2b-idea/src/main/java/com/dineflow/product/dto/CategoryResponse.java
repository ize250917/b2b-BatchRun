/**
 * 文件：CategoryResponse.java
 * 模块：product（商品/库存管理）
 * 作用：商品分类的展示视图，附带该分类当前持有的商品数量。
 * 主要内容：
 *   - from：由 ProductCategory 实体和商品数量构造视图。
 * 依赖：ProductCategory。
 * 被谁使用：CategoryService、CategoryController。
 */
package com.dineflow.product.dto;

import com.dineflow.product.entity.ProductCategory;

import java.time.LocalDateTime;

/**
 * 商品分类视图（扁平结构），包含分类下商品数量的统计。
 *
 * @param id           分类 ID
 * @param name         分类名称
 * @param parentId     父分类 ID，null 表示顶级分类
 * @param sort         展示排序值
 * @param status       启用状态，取值 UserStatus（ENABLED/DISABLED）
 * @param productCount 该分类下的商品数量
 * @param createdAt    创建时间
 */
public record CategoryResponse(Long id, String name, Long parentId, Integer sort, String status,
                               long productCount, LocalDateTime createdAt) {

    /**
     * 由分类实体和商品数量构造视图。
     *
     * @param category     商品分类实体
     * @param productCount 该分类下的商品数量
     * @return 分类视图
     */
    public static CategoryResponse from(ProductCategory category, long productCount) {
        return new CategoryResponse(category.getId(), category.getName(), category.getParentId(),
                category.getSort(), category.getStatus(), productCount, category.getCreatedAt());
    }
}
