/**
 * 文件：DeliveryReview.java
 * 模块：review（评价模块）
 * 作用：配送评价实体，对应数据库表 delivery_review，记录商户对已完成订单的评分、文字评价、
 *       标签以及对应的车辆与司机。
 * 主要内容：
 *   - 字段：订单、商户、车辆、司机、评分、内容、标签、评价时间。
 * 依赖：无。
 * 被谁使用：ReviewService、DeliveryReviewMapper、测试 ReviewTest。
 */
package com.dineflow.review.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 配送评价实体，映射数据库表 delivery_review。
 *
 * <p>一个订单只能有一条评价（order_id 唯一）；车辆与司机从订单所在的配送波次取得。</p>
 */
@Data
@TableName("delivery_review")
public class DeliveryReview {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单 ID，唯一（一单一评），对应列 order_id */
    private Long orderId;

    /** 商户 ID，关联 customer.id，对应列 customer_id */
    private Long customerId;

    /** 车辆 ID，关联 vehicle.id，从订单批次取，对应列 vehicle_id */
    private Long vehicleId;

    /** 司机 ID，关联 employee.id，从订单批次取，对应列 driver_id */
    private Long driverId;

    /** 评分，1–5 星，对应列 rating */
    private Integer rating;

    /** 文字评价内容，对应列 content */
    private String content;

    /** 评价标签，逗号分隔（如：准时、态度好、包装完好），对应列 tags */
    private String tags;

    /** 评价时间，对应列 created_at */
    private LocalDateTime createdAt;
}
