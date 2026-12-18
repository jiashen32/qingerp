package com.lighterp.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "lighterp.wechat")
public class WeChatProperties {

    private String appid = "wx-lighterp-dev";
    private String secret = "";
    /** 开发/测试环境 mock 模式：不调用微信接口 */
    private boolean mock = true;
    /** 账号绑定时 bindTicket 有效期（分钟） */
    private int bindTicketMinutes = 5;
}
