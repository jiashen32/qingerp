package com.lighterp.module.miniapp.service;

/**
 * 微信服务：小程序登录凭证 code 换取 openid（code2Session）。
 * mock 模式由 {@link MockWeChatService} 实现，真实模式由 {@link RealWeChatService} 实现。
 */
public interface WeChatService {

    /**
     * 用 wx.login 获取的 code 换取微信用户 openid。
     *
     * @param code     小程序登录凭证 code
     * @param deviceId 小程序本地设备号（mock 模式下作为稳定 openid 种子）
     * @return 微信 openid
     */
    String code2Session(String code, String deviceId);
}
