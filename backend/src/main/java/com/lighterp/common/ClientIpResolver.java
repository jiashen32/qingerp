package com.lighterp.common;

import com.lighterp.security.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 客户端 IP 解析：默认只信任 TCP 连接的真实来源（{@code request.getRemoteAddr()}）。
 * 仅当显式配置 {@code lighterp.security.trust-forwarded-headers=true}（部署在可信反向代理之后）时，
 * 才读取 {@code X-Forwarded-For} 的最左段，避免客户端伪造该请求头绕过登录 IP 限流或污染日志。
 */
@Component
@RequiredArgsConstructor
public class ClientIpResolver {

    private final SecurityProperties securityProperties;

    /**
     * 解析请求来源 IP。
     *
     * @param request HTTP 请求，可为 null（返回 "unknown"）
     * @return 客户端 IP（未配置可信代理时为 remoteAddr）
     */
    public String resolve(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        if (securityProperties.isTrustForwardedHeaders()) {
            String xff = request.getHeader("X-Forwarded-For");
            if (StrUtils.isNotBlank(xff)) {
                String first = xff.split(",")[0].trim();
                if (StrUtils.isNotBlank(first)) {
                    return StrUtils.truncate(first, 64);
                }
            }
        }
        String remote = request.getRemoteAddr();
        return remote == null ? "unknown" : StrUtils.truncate(remote, 64);
    }
}
