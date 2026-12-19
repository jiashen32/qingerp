package com.lighterp.module.miniapp.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

/**
 * 小程序微信登录请求：wx.login 获取的 code + 本地稳定设备号。
 */
@Getter
@Setter
public class MiniLoginRequest {

    /** wx.login 获取的临时登录凭证 */
    @NotBlank(message = "微信登录凭证不能为空")
    private String code;

    /** 小程序本地生成的设备号（mock 模式下作为 openid 种子） */
    private String deviceId;
}
