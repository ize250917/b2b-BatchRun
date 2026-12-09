/**
 * 文件：LoginUser.java
 * 模块：security（认证与鉴权）
 * 作用：代表已认证登录用户，作为 principal 存入 SecurityContext 并由 JWT 载荷携带。
 * 主要内容：
 *   - LoginUser：记录用户 id、角色、显示名。
 * 依赖：无。
 * 被谁使用：JwtService（签发/解析）、JwtAuthFilter（写入 SecurityContext）、AuthService、AuthController。
 */
package com.dineflow.security;

/**
 * Authenticated principal stored in the SecurityContext and carried by the JWT.
 */
public record LoginUser(Long userId, String role, String displayName) {
}
