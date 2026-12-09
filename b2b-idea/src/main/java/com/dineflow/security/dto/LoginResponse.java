/**
 * 文件：LoginResponse.java
 * 模块：security/dto（认证与鉴权）
 * 作用：登录/当前用户信息的响应体，返回 token 与用户基本身份信息。
 * 主要内容：
 *   - token：JWT（me 接口为 null）；
 *   - userId / role / displayName：用户身份；
 *   - mustChangePassword：是否需要引导改密。
 * 依赖：无。
 * 被谁使用：AuthController、AuthService。
 */
package com.dineflow.security.dto;

/**
 * 登录响应体。
 *
 * @param token               JWT 令牌，查询当前用户（/me）时恒为 null
 * @param userId              用户 id（员工 id 或客户 id）
 * @param role                角色（OWNER/DISPATCHER/DRIVER/LOADER/CUSTOMER）
 * @param displayName         显示名（员工姓名或客户名称）
 * @param mustChangePassword  是否需要修改初始密码
 */
public record LoginResponse(
        String token,
        Long userId,
        String role,
        String displayName,
        Boolean mustChangePassword) {
}
