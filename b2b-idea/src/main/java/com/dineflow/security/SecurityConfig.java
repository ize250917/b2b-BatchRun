/**
 * 文件：SecurityConfig.java
 * 模块：security（认证与鉴权）
 * 作用：Spring Security 核心配置，定义无状态 JWT 鉴权规则、公开路径、异常响应与 CORS。
 * 主要内容：
 *   - securityFilterChain：过滤器链与访问规则；
 *   - corsConfigurationSource：CORS 跨域配置；
 *   - writeError：以统一 ApiResponse 输出认证/授权失败信息。
 * 依赖：JwtAuthFilter、ObjectMapper；Spring Security 6。
 * 被谁使用：由 Spring 容器加载；密码编码器由 common/PasswordConfig 提供。
 */
package com.dineflow.security;

import com.dineflow.common.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 安全配置类。无状态会话、关闭 CSRF，放行 /api/auth/login、/api/health；
 * 其余请求需认证。/api/admin/** 的角色限制由各 Controller 的 @PreAuthorize 声明（启用方法级安全）。
 * 认证失败返回 401“未登录或登录已过期”，权限不足返回 403“无权访问”。
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final ObjectMapper objectMapper;

    /**
     * 配置过滤器链：关闭 CSRF、启用 CORS、无状态会话、放行公开路径、
     * 统一异常响应，并把 JwtAuthFilter 加到用户名密码过滤器之前。
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/api/health").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, cause) ->
                                writeError(response, HttpStatus.UNAUTHORIZED, "未登录或登录已过期"))
                        .accessDeniedHandler((request, response, cause) ->
                                writeError(response, HttpStatus.FORBIDDEN, "无权访问")))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * 配置 CORS：允许 localhost:5173 前端跨域访问。
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:5173"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    // 以统一 ApiResponse 结构输出认证/授权失败响应。
    private void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(status.value(), message));
    }
}
