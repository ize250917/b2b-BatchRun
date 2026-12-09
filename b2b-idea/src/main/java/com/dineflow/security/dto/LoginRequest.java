/**
 * 文件：LoginRequest.java
 * 模块：security/dto（认证与鉴权）
 * 作用：登录接口的请求体，携带登录账号、密码与登录类型。
 * 主要内容：
 *   - username：登录账号（员工账号或客户手机号）；
 *   - password：明文密码；
 *   - type：登录类型 ADMIN/CUSTOMER。
 * 依赖：jakarta.validation 注解。
 * 被谁使用：AuthController、AuthService。
 */
package com.dineflow.security.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 登录请求体。
 *
 * @param username 登录账号：ADMIN 为员工账号，CUSTOMER 为客户手机号
 * @param password 明文密码
 * @param type     登录类型，仅允许 ADMIN 或 CUSTOMER
 */
public record LoginRequest(
        @NotBlank(message = "用户名不能为空") String username,
        @NotBlank(message = "密码不能为空") String password,
        @NotBlank(message = "登录类型不能为空")
        @Pattern(regexp = "ADMIN|CUSTOMER", message = "登录类型必须为 ADMIN 或 CUSTOMER") String type) {
}
