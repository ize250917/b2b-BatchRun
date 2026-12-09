/**
 * 文件：OrderStatus.java
 * 模块：common/enums（公共枚举）
 * 作用：定义订单的全生命周期状态，覆盖从待付款到完成/取消/异常的完整流转。
 * 主要内容：
 *   - PENDING_PAYMENT：待付款；
 *   - PENDING_DELIVERY：待配送；
 *   - DELIVERING：配送中；
 *   - COMPLETED：已完成；
 *   - CANCELED：已取消；
 *   - ABNORMAL：异常。
 * 约定：状态用于订单流程流转控制与状态日志记录。
 * 被谁使用：CustomerAddressService、OrderStatusLog（实体与 Mapper）、DataSeeder。
 */
package com.dineflow.common.enums;

/**
 * 订单状态枚举。
 */
public enum OrderStatus {
    PENDING_PAYMENT,  // 待付款
    PENDING_ASSIGN,   // 待分配（已支付，等待 23:59 自动分车）
    ASSIGNED,         // 已分车
    PENDING_DELIVERY, // 旧状态，保留不用
    DELIVERING,       // 配送中
    COMPLETED,        // 已完成
    CANCELED,         // 已取消
    ABNORMAL          // 异常
}
