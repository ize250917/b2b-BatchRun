/**
 * 文件：OrderStatusLog.java
 * 模块：order（订单模块）
 * 作用：订单状态流转日志实体，对应数据库表 order_status_log，记录订单每次状态变更的
 *       变更前状态、变更后状态、操作人、备注与时间，用于追溯订单生命周期。
 * 主要内容：
 *   - 字段：订单 ID、变更前/后状态、操作人 ID、备注、创建时间。
 * 依赖：无。
 * 被谁使用：DataSeeder（种子数据）；暂无独立 Service/Controller 引用。
 */
package com.dineflow.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单状态流转日志实体，映射数据库表 order_status_log。
 *
 * <p>每次订单状态变更追加一条记录，fromStatus 在订单创建（首次落状态）时为 null，
 * toStatus 为变更后的状态，取值见 {@code OrderStatus}。</p>
 */
@Data
@TableName("order_status_log")
public class OrderStatusLog {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单 ID，对应列 order_id，关联订单表 */
    private Long orderId;

    /** 变更前状态，对应列 from_status，订单首次创建时可为 null */
    private String fromStatus;

    /** 变更后状态，对应列 to_status，取值见 OrderStatus */
    private String toStatus;

    /** 操作人（员工）ID，对应列 operator_id，关联员工表 */
    private Long operatorId;

    /** 备注，对应列 remark */
    private String remark;

    /** 创建时间，对应列 created_at */
    private LocalDateTime createdAt;
}
