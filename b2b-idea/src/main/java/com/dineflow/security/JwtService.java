/**
 * 文件：JwtService.java
 * 模块：security（认证与鉴权）
 * 作用：负责 JWT 的签发与解析，登录时签发 token，过滤器校验时解析 token。
 * 主要内容：
 *   - issue：签发 token；
 *   - parse：解析 token 还原为 LoginUser。
 * 依赖：jjwt（Jwts/Claims/Keys）；密钥来自 app.jwt.secret，有效期 app.jwt.expiry-hours（默认 12 小时）。
 * 被谁使用：AuthService（签发）、JwtAuthFilter（解析）。
 */
package com.dineflow.security;

import com.dineflow.common.BizException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * JWT 服务。使用 HMAC-SHA 密钥（由配置 app.jwt.secret 生成）签发与校验 token。
 * 载荷包含 sub（用户 id）、role（角色）、displayName（显示名）；过期时间由 app.jwt.expiry-hours 决定。
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final long expiryHours;

    /**
     * 构造 JWT 服务。
     *
     * @param secret      签名密钥（app.jwt.secret）
     * @param expiryHours token 有效期小时数（app.jwt.expiry-hours，默认 12）
     */
    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiry-hours:12}") long expiryHours) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiryHours = expiryHours;
    }

    /**
     * 签发 JWT。
     * 载荷包含 sub（用户 id）、role、displayName，有效期 expiryHours 小时。
     *
     * @param user 登录用户
     * @return JWT 字符串
     */
    public String issue(LoginUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.userId()))
                .claim("role", user.role())
                .claim("displayName", user.displayName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiryHours, ChronoUnit.HOURS)))
                .signWith(key)
                .compact();
    }

    /**
     * 解析并校验 JWT，还原为 LoginUser。
     * token 无效、被篡改或过期时抛 401“登录已过期或凭证无效”。
     *
     * @param token JWT 字符串
     * @return 从载荷解析出的登录用户
     */
    public LoginUser parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return new LoginUser(
                    Long.valueOf(claims.getSubject()),
                    claims.get("role", String.class),
                    claims.get("displayName", String.class));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BizException(HttpStatus.UNAUTHORIZED, "登录已过期或凭证无效");
        }
    }
}
