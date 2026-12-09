/**
 * 文件：OriginType.java
 * 模块：common/enums（公共枚举）
 * 作用：定义业务记录的来源类型，区分是客户自助操作还是后台管理员操作。
 * 主要内容：
 *   - CUSTOMER：客户来源；
 *   - ADMIN：管理员/后台来源。
 * 约定：用于标识订单等记录的发起方。
 * 被谁使用：DataSeeder（初始化种子数据）。
 */
package com.dineflow.common.enums;

/**
 * 来源类型枚举。
 */
public enum OriginType {
    CUSTOMER, // 客户来源
    ADMIN     // 管理员/后台来源
}
