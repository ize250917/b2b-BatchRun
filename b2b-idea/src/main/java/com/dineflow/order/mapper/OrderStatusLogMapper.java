/**
 * 文件：OrderStatusLogMapper.java
 * 模块：order（订单模块）
 * 作用：订单状态流转日志的 MyBatis-Plus Mapper，对应实体 OrderStatusLog 与数据库表
 *       order_status_log，通过继承 BaseMapper 提供状态日志的通用增删改查能力。
 * 主要内容：
 *   - 继承 BaseMapper&lt;OrderStatusLog&gt;，无自定义方法。
 * 依赖：OrderStatusLog 实体。
 * 被谁使用：DataSeeder（种子数据）；暂无独立 Service/Controller 引用。
 */
package com.dineflow.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.order.entity.OrderStatusLog;

/**
 * 订单状态流转日志 Mapper。
 *
 * <p>继承 {@link BaseMapper}，即拥有针对 order_status_log 表的通用 CRUD，无需手写 SQL。
 * 暂无额外自定义查询方法。</p>
 */
public interface OrderStatusLogMapper extends BaseMapper<OrderStatusLog> {
}
