/**
 * 文件：ProductCategoryMapper.java
 * 模块：product（商品/库存管理）
 * 作用：商品分类表 product_category 的 MyBatis-Plus 数据访问接口。
 * 主要内容：
 *   - 继承 BaseMapper&lt;ProductCategory&gt;，获得通用 CRUD 能力，无自定义方法。
 * 依赖：无。
 * 被谁使用：CategoryService。
 */
package com.dineflow.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.product.entity.ProductCategory;

/**
 * 商品分类 Mapper，对应实体 ProductCategory 与表 product_category。
 * 仅继承 BaseMapper 提供通用 CRUD，无自定义 SQL。
 */
public interface ProductCategoryMapper extends BaseMapper<ProductCategory> {
}
