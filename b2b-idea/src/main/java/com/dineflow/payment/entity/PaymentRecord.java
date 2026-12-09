/**
 * 文件：PaymentRecord.java
 * 模块：payment（支付模块）
 * 作用：支付记录实体，对应数据库表 payment_record，记录一笔订单的支付流水：支付流水号、
 *       支付金额、支付方式、支付状态、第三方回调原始报文以及支付完成时间，用于对账与追溯。
 * 主要内容：
 *   - 字段：支付流水号、订单关联、金额、支付方式/状态、回调原始报文、支付完成时间、创建时间。
 * 依赖：PayStatus 枚举（common 模块）。
 * 被谁使用：当前仅有 PaymentRecordMapper 通过 MyBatis-Plus 映射，暂无业务层引用（支付模块预留）。
 */
package com.dineflow.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付记录实体，映射数据库表 payment_record。
 *
 * <p>一笔订单可能对应一条或多条支付记录，payStatus 取值见 {@code PayStatus}；
 * rawPayload 用于保存第三方支付回调的原始 JSON 报文，便于对账与问题排查。</p>
 */
@Data
@TableName("payment_record")
public class PaymentRecord {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 支付流水号，业务唯一编号，对应列 payment_no */
    private String paymentNo;

    /** 关联订单 ID，对应列 order_id，关联订单表 */
    private Long orderId;

    /** 支付金额（元），对应列 amount */
    private BigDecimal amount;

    /** 支付方式，对应列 pay_method（如微信、支付宝等） */
    private String payMethod;

    /** 支付状态，对应列 pay_status，取值见 PayStatus（未支付/已支付/已退款） */
    private String payStatus;

    /** 第三方支付回调原始报文（JSON），对应列 raw_payload */
    private String rawPayload;

    /** 支付完成时间，对应列 paid_at，未支付时为 null */
    private LocalDateTime paidAt;

    /** 创建时间，对应列 created_at */
    private LocalDateTime createdAt;
}
