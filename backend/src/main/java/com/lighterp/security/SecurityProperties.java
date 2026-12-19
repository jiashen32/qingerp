package com.lighterp.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "lighterp.security")
public class SecurityProperties {

    /** 连续登录失败锁定阈值 */
    private int loginFailLimit = 5;
    /** 失败计数/锁定时长（分钟） */
    private int loginFailMinutes = 10;
    /** 图形验证码有效期（秒） */
    private int captchaExpireSeconds = 120;
    /** CORS 允许的来源（逗号分隔） */
    private String allowedOrigins = "http://localhost:5173,http://127.0.0.1:5173";
    /** 登录接口单 IP 每分钟最大请求数 */
    private int loginRateLimitPerMinute = 20;
    /**
     * 是否信任代理传入的 X-Forwarded-For（默认 false）。
     * 仅当应用部署在会覆盖该请求头的可信反向代理之后时才可开启，否则客户端可伪造 IP 绕过限流/污染日志。
     */
    private boolean trustForwardedHeaders = false;
}
