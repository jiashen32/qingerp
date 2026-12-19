package com.lighterp.module.miniapp.service;

import com.lighterp.common.StrUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 微信服务 mock 实现（开发/测试环境）：不调用微信接口，openid = "mock_" + (deviceId 或 code)。
 */
@Service
@ConditionalOnProperty(prefix = "lighterp.wechat", name = "mock", havingValue = "true")
public class MockWeChatService implements WeChatService {

    /** mock 前缀，与真实 openid 区分 */
    private static final String MOCK_PREFIX = "mock_";

    @Override
    public String code2Session(String code, String deviceId) {
        // 优先使用稳定的设备号，保证同一设备重复 login 得到相同 openid
        String seed = StrUtils.isNotBlank(deviceId) ? deviceId.trim() : code;
        return MOCK_PREFIX + (seed == null ? "" : seed.trim());
    }
}
