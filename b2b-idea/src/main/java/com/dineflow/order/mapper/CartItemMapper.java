/**
 * 文件：CartItemMapper.java
 * 模块：order（订单模块）
 * 作用：购物车条目的 MyBatis-Plus Mapper，对应实体 CartItem 与数据库表 cart_item，
 *       通过继承 BaseMapper 获得通用的增删改查与分页能力。
 * 主要内容：
 *   - 继承 BaseMapper&lt;CartItem&gt;，无自定义方法。
 * 依赖：CartItem 实体。
 * 被谁使用：当前暂无业务层引用（购物车功能预留），由 Spring 容器加载。
 */
package com.dineflow.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.order.entity.CartItem;

/**
 * 购物车条目 Mapper。
 *
 * <p>继承 {@link BaseMapper}，即拥有针对 cart_item 表的通用 CRUD，无需手写 SQL。
 * 暂无额外自定义查询方法。</p>
 */
public interface CartItemMapper extends BaseMapper<CartItem> {
}
