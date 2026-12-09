/**
 * 文件：JwtAuthFilter.java
 * 模块：security（认证与鉴权）
 * 作用：JWT 认证过滤器，每次请求解析 Authorization 头中的 Bearer token 并写入 SecurityContext。
 * 主要内容：
 *   - doFilterInternal：解析 token、构造认证对象并写入 SecurityContext。
 * 依赖：JwtService；Spring Security 的 SecurityContextHolder。
 * 被谁使用：由 SecurityConfig 注册到过滤器链（位于 UsernamePasswordAuthenticationFilter 之前）。
 */
package com.dineflow.security;

import com.dineflow.common.BizException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器，每次请求执行一次（OncePerRequestFilter）。
 * 从请求头 Authorization 提取 “Bearer <token>”，解析成功则写入 SecurityContext；
 * 解析失败（token 无效/过期）则清空上下文，不阻断请求，交由后续鉴权决定是否 401。
 */
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    /**
     * 执行过滤逻辑。
     * 仅当请求头带有合法 Bearer token 时尝试解析并写入认证信息；
     * 无 token 或解析失败时不设置认证，继续放行到后续过滤器。
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            try {
                LoginUser user = jwtService.parse(header.substring(BEARER_PREFIX.length()));
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (BizException ex) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
