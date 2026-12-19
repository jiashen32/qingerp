package com.lighterp.module.miniapp.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * 小程序登录结果：已绑定返回 token + user + roles + perms；未绑定返回 needBind=true 与 bindTicket。
 */
@Getter
@Setter
public class MiniLoginVO {

    /** 微信登录凭证换取的登录令牌（未绑定时为 null） */
    private String token;
    /** 令牌有效期（秒） */
    private Long expiresIn;
    /** 是否需要绑定 ERP 账号 */
    private Boolean needBind = Boolean.FALSE;
    /** 绑定凭证（仅 needBind=true 时返回，Redis 5 分钟有效） */
    private String bindTicket;
    private MiniProfileVO.UserInfo user;
    private List<String> roles = new ArrayList<>();
    private List<String> perms = new ArrayList<>();
}
