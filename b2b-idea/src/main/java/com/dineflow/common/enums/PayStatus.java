/**
 * 文件：PayStatus.java
 * 模块：common/enums（公共枚举）
 * 作用：定义订单的支付状态，跟踪订单款项是否到账及退款情况。
 * 主要内容：
 *   - UNPAID：未支付；
 *   - PAID：已支付；
 *   - REFUNDED：已退款。
 * 约定：用于订单账务与客户欠款统计。
 * 被谁使用：CustomerService、DataSeeder。
 */
package com.dineflow.common.enums;

/**
 * 支付状态枚举。
 */
public enum PayStatus {
    UNPAID,   // 未支付
    PAID,     // 已支付
    REFUNDED  // 已退款
}
