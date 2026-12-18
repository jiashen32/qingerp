package com.lighterp.module.system.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 登录用户信息（GET /api/auth/info 返回 data 的一部分）。
 */
@Getter
@Setter
public class AuthInfoVO {

    private UserInfo user;
    private List<String> roles;
    private List<String> perms;
    private List<MenuVO> menus;

    @Getter
    @Setter
    public static class UserInfo {
        private Long id;
        private String username;
        private String nickname;
        private String avatar;
        private String phone;
        private String email;
    }
}
