/**
 * 文件：StockChangeType.java
 * 模块：common/enums（公共枚举）
 * 作用：定义库存变动的类型，用于区分库存增减的业务原因并记录日志。
 * 主要内容：
 *   - ORDER：下单扣减；
 *   - CANCEL：取消订单回补；
 *   - ADJUST：人工盘点调整；
 *   - REPLENISH：补货/入库。
 * 约定：用于库存流水记录与对账。
 * 被谁使用：StockService、DataSeeder。
 */
package com.dineflow.common.enums;

/**
 * 库存变动类型枚举。
 */
public enum StockChangeType {
    ORDER,     // 下单扣减
    CANCEL,    // 取消订单回补
    ADJUST,    // 人工盘点调整
    REPLENISH  // 补货/入库
}
