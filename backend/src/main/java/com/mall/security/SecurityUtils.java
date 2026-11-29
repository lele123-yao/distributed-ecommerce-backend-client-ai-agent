package com.mall.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户工具类
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static LoginUser getLoginUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser loginUser) {
            return loginUser;
        }
        return null;
    }

    public static Long getUserId() {
        LoginUser loginUser = getLoginUser();
        return loginUser == null ? null : loginUser.getUserId();
    }

    /**
     * 当前登录用户类型：admin 运营后台 / user C 端会员
     */
    public static String getUserType() {
        LoginUser loginUser = getLoginUser();
        return loginUser == null ? null : loginUser.getUserType();
    }

    /**
     * 当前登录会员ID（非会员登录返回 null）
     */
    public static Long getMemberId() {
        LoginUser loginUser = getLoginUser();
        return loginUser != null && JwtTokenProvider.USER_TYPE_USER.equals(loginUser.getUserType())
                ? loginUser.getUserId() : null;
    }
}
