/**
 * 文件：Order.java
 * 模块：order（订单模块）
 * 作用：订单主表实体，对应数据库表 orders，记录客户一次下单的完整信息：下单客户、收货地址与
 *       联系人快照、所属配送区域、订单与支付状态、配送日期、金额及箱数/重量/体积汇总、
 *       订单来源、取消与异常原因等。
 * 主要内容：
 *   - 字段：订单号、客户/地址/区域关联、状态字段、配送日期、金额与物流量汇总、版本与推送标记、备注。
 * 依赖：OrderStatus / PayStatus / OriginType 枚举（common 模块）。
 * 被谁使用：CustomerService（客户详情与消费统计）、CustomerAddressService（删除地址引用校验）、DataSeeder（种子数据）。
 */
package com.dineflow.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 订单实体，映射数据库表 orders。
 *
 * <p>一条订单对应一位客户的一次采购，收货信息（地址、联系人、电话）以快照形式冗余存储，
 * 保证地址后续被修改或删除时历史订单仍可追溯。状态取值约定：status 见 {@code OrderStatus}，
 * payStatus 见 {@code PayStatus}，origin 见 {@code OriginType}。</p>
 */
@Data
@TableName("orders")
public class Order {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单号，业务唯一编号，对应列 order_no */
    private String orderNo;

    /** 下单客户 ID，对应列 customer_id，关联客户表 */
    private Long customerId;

    /** 收货地址 ID，对应列 address_id，关联客户地址表 */
    private Long addressId;

    /** 收货地址快照，对应列 address_snapshot，下单时冗余保存地址文本 */
    private String addressSnapshot;

    /** 收货人姓名快照，对应列 contact_name_snapshot */
    private String contactNameSnapshot;

    /** 收货人电话快照，对应列 contact_phone_snapshot */
    private String contactPhoneSnapshot;

    /** 所属配送区域 ID，对应列 region_id，关联区域表 */
    private Long regionId;

    /** 订单状态，对应列 status，取值见 OrderStatus（待付款/待配送/配送中/已完成/已取消/异常） */
    private String status;

    /** 支付状态，对应列 pay_status，取值见 PayStatus（未支付/已支付/已退款） */
    private String payStatus;

    /** 期望配送日期，对应列 delivery_date */
    private LocalDate deliveryDate;

    /** 预约送达开始时间，对应列 appointment_start */
    private LocalDateTime appointmentStart;

    /** 预约送达结束时间，对应列 appointment_end */
    private LocalDateTime appointmentEnd;

    /** 收货地址经度快照，对应列 longitude，用于分单聚类 */
    private BigDecimal longitude;

    /** 收货地址纬度快照，对应列 latitude，用于分单聚类 */
    private BigDecimal latitude;

    /** 订单总当量，对应列 equivalent_total */
    private BigDecimal equivalentTotal;

    /** 关联配送波次 ID，对应列 wave_id，未分配波次时为 null */
    private Long waveId;

    /** 订单总金额（元），对应列 total_amount */
    private BigDecimal totalAmount;

    /** 订单总箱数，对应列 total_boxes */
    private Integer totalBoxes;

    /** 订单总重量（kg），对应列 total_weight_kg */
    private BigDecimal totalWeightKg;

    /** 订单总体积（m³），对应列 total_volume_m3 */
    private BigDecimal totalVolumeM3;

    /** 乐观锁版本号，对应列 version，用于并发更新控制 */
    private Integer version;

    /** 是否已推送（关联）到配送波次，对应列 pushed */
    private Boolean pushed;

    /** 订单来源，对应列 origin，取值见 OriginType（客户下单/管理员代下单） */
    private String origin;

    /** 取消原因，对应列 cancel_reason，仅取消订单有值 */
    private String cancelReason;

    /** 异常原因，对应列 abnormal_reason，仅异常订单有值 */
    private String abnormalReason;

    /** 备注，对应列 remark */
    private String remark;

    /** 创建时间，对应列 created_at */
    private LocalDateTime createdAt;
}
