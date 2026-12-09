/**
 * 文件：AuditAction.java
 * 模块：common/enums（公共枚举）
 * 作用：定义审计日志的操作类型，用于标识每一条后台操作记录属于哪类业务动作。
 * 主要内容：
 *   - CONFIG_UPDATE：配置更新；
 *   - PRICE_UPDATE：价格更新；
 *   - PRODUCT_BATCH：商品批量操作；
 *   - STOCK_ADJUST：库存调整；
 *   - ORDER_CANCEL：订单取消；
 *   - ORDER_ADDRESS_UPDATE：订单地址修改；
 *   - ORDER_RESOLVE：订单处理/解决；
 *   - WAVE_VOID：波次作废。
 * 约定：用于审计日志分类展示与追溯。
 * 被谁使用：ProductService、StockService、CustomerPriceService、SysConfigService、
 *           DataSeeder 等写入审计日志的场景。
 */
package com.dineflow.common.enums;

/**
 * 审计操作类型枚举。
 */
public enum AuditAction {
    CONFIG_UPDATE,        // 配置更新
    PRICE_UPDATE,         // 价格更新
    PRODUCT_BATCH,        // 商品批量操作
    STOCK_ADJUST,         // 库存调整
    ORDER_CANCEL,         // 订单取消
    ORDER_ADDRESS_UPDATE, // 订单地址修改
    ORDER_RESOLVE,        // 订单处理/解决
    WAVE_VOID             // 波次作废
}
