/**
 * 文件：EmployeeRole.java
 * 模块：common/enums（公共枚举）
 * 作用：定义员工（账号）的角色类型，用于区分不同岗位的职责与权限边界。
 * 主要内容：
 *   - OWNER：老板/店主；
 *   - DISPATCHER：调度员；
 *   - DRIVER：司机；
 *   - LOADER：装卸员。
 * 约定：角色用于登录身份判定与权限控制。
 * 被谁使用：EmployeeService、VehicleService、DataSeeder。
 */
package com.dineflow.common.enums;

/**
 * 员工角色枚举。
 */
public enum EmployeeRole {
    OWNER,      // 老板/店主
    DISPATCHER, // 调度员
    DRIVER,     // 司机
    LOADER      // 装卸员
}
