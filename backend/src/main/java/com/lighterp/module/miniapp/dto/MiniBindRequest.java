package com.lighterp.module.miniapp.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

/**
 * 小程序首次登录绑定 ERP 账号请求。
 */
@Getter
@Setter
public class MiniBindRequest {

    @NotBlank(message = "绑定凭证不能为空")
    private String bindTicket;

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
}
