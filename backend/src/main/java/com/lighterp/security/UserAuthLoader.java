package com.lighterp.security;

/**
 * 根据 userId 从数据库加载登录用户（角色、权限）。
 * 由 system 模块实现。
 */
public interface UserAuthLoader {

    /**
     * 返回带 roles/perms 的 LoginUser；用户不存在/已删除返回 null。
     */
    LoginUser loadLoginUser(Long userId, String client, String jti);
}
