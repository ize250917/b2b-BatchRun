/**
 * 文件：AuthController.java
 * 模块：security（认证与鉴权）
 * 作用：认证接口的 REST 入口，对外暴露登录、查询当前用户、修改密码三个接口。
 * 主要内容：
 *   - login：登录（员工/客户）；
 *   - me：查询当前登录用户信息；
 *   - changePassword：修改当前登录用户密码。
 * 依赖：AuthService 完成实际业务；jakarta.validation 做入参校验。
 * 被谁使用：由 Spring MVC 路由，前端（b2b-web）通过 /api/auth/** 调用。
 */
package com.dineflow.security;

import com.dineflow.common.ApiResponse;
import com.dineflow.security.dto.ChangePasswordRequest;
import com.dineflow.security.dto.LoginRequest;
import com.dineflow.security.dto.LoginResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证控制器，路由前缀 /api/auth。
 * 三个接口均登录即可访问（无角色限制）；登录接口为公开路径，见 SecurityConfig。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** 登录：校验账号密码，成功返回 JWT 与用户信息。 */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    /** 查询当前登录用户信息（从 SecurityContext 中的 LoginUser 获取）。 */
    @GetMapping("/me")
    public ApiResponse<LoginResponse> me(@AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(authService.me(current));
    }

    /** 修改当前登录用户密码，需校验旧密码。 */
    @PostMapping("/password")
    public ApiResponse<Void> changePassword(@AuthenticationPrincipal LoginUser current,
                                            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(current, request);
        return ApiResponse.ok();
    }
}
