package com.lighterp.module.miniapp.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

/**
 * 小程序开发模式账号密码登录请求（仅 mock 模式开放）。
 */
@Getter
@Setter
public class MiniDevLoginRequest {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
}
