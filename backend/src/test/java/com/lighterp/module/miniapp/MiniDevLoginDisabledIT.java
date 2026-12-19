package com.lighterp.module.miniapp;

import com.lighterp.support.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 小程序开发模式登录禁用测试：lighterp.wechat.mock=false（真实微信模式）时 dev-login 接口不可用。
 * 独立 Spring 上下文（@TestPropertySource 覆盖属性）。
 */
@TestPropertySource(properties = "lighterp.wechat.mock=false")
class MiniDevLoginDisabledIT extends BaseIntegrationTest {

    @Test
    void devLoginIsDisabledWhenMockOff() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/mini/auth/dev-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "admin", "password", "admin123"))))
                .andReturn();
        assertThat(r.getResponse().getStatus()).isIn(403, 404);
        assertThat(json(r).path("msg").asText()).contains("禁用");
    }
}
