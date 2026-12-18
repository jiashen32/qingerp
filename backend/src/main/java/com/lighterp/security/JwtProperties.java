package com.lighterp.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "lighterp.jwt")
public class JwtProperties {

    /** HS256 密钥（UTF-8 字节数须 ≥ 32） */
    private String secret;
    /** token 过期小时数 */
    private int expireHours = 2;
    /** Redis 登录态滑动续期分钟数 */
    private int refreshMinutes = 30;
}
