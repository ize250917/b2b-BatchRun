/**
 * 文件：UserStatus.java
 * 模块：common/enums（公共枚举）
 * 作用：定义用户（账号）的启停状态，用于控制账号能否登录系统。
 * 主要内容：
 *   - ENABLED：启用；
 *   - DISABLED：停用。
 * 约定：停用账号通常无法登录，也用于软性禁用员工、客户或基础资料。
 * 被谁使用：CustomerService、CategoryService、VehicleService、RegionService、
 *           EmployeeService、AuthService、DataSeeder。
 */
package com.dineflow.common.enums;

/**
 * 用户状态枚举。
 */
public enum UserStatus {
    ENABLED,  // 启用
    DISABLED  // 停用
}
