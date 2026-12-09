/**
 * 文件：OrderItemMapper.java
 * 模块：order（订单模块）
 * 作用：订单明细的 MyBatis-Plus Mapper，对应实体 OrderItem 与数据库表 order_item，
 *       通过继承 BaseMapper 提供订单明细的通用增删改查能力。
 * 主要内容：
 *   - 继承 BaseMapper&lt;OrderItem&gt;，无自定义方法。
 * 依赖：OrderItem 实体。
 * 被谁使用：DataSeeder（种子数据）；暂无独立 Service/Controller 引用。
 */
package com.dineflow.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.order.entity.OrderItem;

/**
 * 订单明细 Mapper。
 *
 * <p>继承 {@link BaseMapper}，即拥有针对 order_item 表的通用 CRUD，无需手写 SQL。
 * 暂无额外自定义查询方法。</p>
 */
public interface OrderItemMapper extends BaseMapper<OrderItem> {
}
