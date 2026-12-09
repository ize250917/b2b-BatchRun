/**
 * 文件：OrderMapper.java
 * 模块：order（订单模块）
 * 作用：订单的 MyBatis-Plus Mapper，对应实体 Order 与数据库表 orders，通过继承 BaseMapper
 *       提供订单的通用增删改查能力，供客户详情聚合、地址引用校验、种子数据等场景查询订单。
 * 主要内容：
 *   - 继承 BaseMapper&lt;Order&gt;，无自定义方法。
 * 依赖：Order 实体。
 * 被谁使用：CustomerService、CustomerAddressService、DataSeeder。
 */
package com.dineflow.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.order.entity.Order;

/**
 * 订单 Mapper。
 *
 * <p>继承 {@link BaseMapper}，即拥有针对 orders 表的通用 CRUD，无需手写 SQL。
 * 业务上多配合 LambdaQueryWrapper 做按客户、地址、支付状态等条件查询。</p>
 */
public interface OrderMapper extends BaseMapper<Order> {
}
