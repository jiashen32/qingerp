package com.lighterp.module.miniapp.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.JsonUtils;
import com.lighterp.common.StrUtils;
import com.lighterp.security.WeChatProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 微信服务真实实现（生产环境）：调用微信 jscode2session 接口用 code 换取 openid。
 * errcode 非 0 或未返回 openid 时抛出业务异常。
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "lighterp.wechat", name = "mock", havingValue = "false", matchIfMissing = true)
public class RealWeChatService implements WeChatService {

    private static final String HOST = "api.weixin.qq.com";
    private static final String PATH = "/sns/jscode2session";

    private final WeChatProperties properties;

    public RealWeChatService(WeChatProperties properties) {
        this.properties = properties;
    }

    @Override
    public String code2Session(String code, String deviceId) {
        if (StrUtils.isBlank(code)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "微信登录凭证不能为空");
        }
        if (StrUtils.isBlank(properties.getAppid()) || StrUtils.isBlank(properties.getSecret())) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "微信小程序配置缺失");
        }
        String body;
        try {
            body = RestClient.create().get()
                    .uri(builder -> builder.scheme("https").host(HOST).path(PATH)
                            .queryParam("appid", properties.getAppid())
                            .queryParam("secret", properties.getSecret())
                            .queryParam("js_code", code)
                            .queryParam("grant_type", "authorization_code")
                            .build())
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            log.warn("调用微信 jscode2session 失败: {}", e.getMessage());
            throw new BizException(ErrorCode.INTERNAL_ERROR, "微信登录服务暂不可用，请稍后重试");
        }
        JsonNode node;
        try {
            node = JsonUtils.mapper().readTree(body == null ? "" : body);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "微信登录响应解析失败");
        }
        int errcode = node.path("errcode").asInt(0);
        String openid = node.path("openid").asText("");
        if (errcode != 0 || StrUtils.isBlank(openid)) {
            String errmsg = node.path("errmsg").asText("未知错误");
            log.warn("微信 jscode2session 返回失败: errcode={}, errmsg={}", errcode, errmsg);
            throw new BizException(ErrorCode.BAD_REQUEST, "微信登录失败：" + errmsg);
        }
        return openid;
    }
}
