/**
 * 文件：ChangePasswordRequest.java
 * 模块：security/dto（认证与鉴权）
 * 作用：修改密码接口的请求体，携带旧密码与新密码。
 * 主要内容：
 *   - oldPassword：旧密码（必填）；
 *   - newPassword：新密码（必填，长度 6-64）。
 * 依赖：jakarta.validation 注解。
 * 被谁使用：AuthController、AuthService。
 */
package com.dineflow.security.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改密码请求体。
 *
 * @param oldPassword 当前密码，不能为空
 * @param newPassword 新密码，不能为空且长度 6-64 位
 */
public record ChangePasswordRequest(
        @NotBlank(message = "原密码不能为空") String oldPassword,
        @NotBlank(message = "新密码不能为空")
        @Size(min = 6, max = 64, message = "新密码长度需为 6-64 位") String newPassword) {
}
