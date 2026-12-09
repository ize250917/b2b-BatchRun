package com.dineflow.security;

import com.dineflow.common.BizException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户的静态快捷访问工具。
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static LoginUser get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser user)) {
            throw new BizException(HttpStatus.UNAUTHORIZED, "未登录或登录已过期");
        }
        return user;
    }

    public static Long id() {
        return get().userId();
    }

    public static String role() {
        return get().role();
    }

    public static String displayName() {
        return get().displayName();
    }
}
