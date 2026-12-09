/**
 * 文件：ProductStatus.java
 * 模块：common/enums（公共枚举）
 * 作用：定义商品的上架状态，控制商品是否可被客户下单采购。
 * 主要内容：
 *   - ON_SALE：在售；
 *   - OFF_SALE：下架。
 * 约定：下架商品不可下单。
 * 被谁使用：ProductService、DataSeeder。
 */
package com.dineflow.common.enums;

/**
 * 商品状态枚举。
 */
public enum ProductStatus {
    ON_SALE,  // 在售
    OFF_SALE  // 下架
}
