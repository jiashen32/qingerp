package com.lighterp.common;

import com.lighterp.security.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户工具。
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static LoginUser getLoginUser() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated()) {
            return null;
        }
        Object p = a.getPrincipal();
        if (p instanceof LoginUser lu) {
            return lu;
        }
        return null;
    }

    public static Long getUserId() {
        LoginUser u = getLoginUser();
        return u == null ? null : u.getUserId();
    }

    public static String getUsername() {
        LoginUser u = getLoginUser();
        return u == null ? null : u.getUsername();
    }

    public static String getNickname() {
        LoginUser u = getLoginUser();
        return u == null ? null : u.getNickname();
    }

    public static String getClient() {
        LoginUser u = getLoginUser();
        return u == null ? null : u.getClient();
    }
}
