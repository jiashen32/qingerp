package com.lighterp.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.RedisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 集成测试基类：@SpringBootTest + MockMvc + test profile（lighterp_test 库、Redis DB 15）。
 * 提供图形验证码读取、PC 登录、小程序 dev-login 等常用助手。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected RedisService redisService;

    /** 获取图形验证码 uuid，并从 Redis 读取正确答案 */
    protected String[] captcha() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/auth/captcha")).andExpect(status().isOk()).andReturn();
        JsonNode node = objectMapper.readTree(r.getResponse().getContentAsString());
        String uuid = node.path("data").path("uuid").asText();
        String code = redisService.get(CacheKeys.captcha(uuid));
        return new String[]{uuid, code};
    }

    /** PC 端账号密码登录，返回 token */
    protected String login(String username, String password) throws Exception {
        // 避免测试间触发 IP 限流
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"));
        String[] c = captcha();
        String body = objectMapper.writeValueAsString(Map.of(
                "username", username, "password", password,
                "captchaUuid", c[0], "captchaCode", c[1]));
        MvcResult r = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    /** 小程序开发模式账号密码登录（mock 开启），返回 token */
    protected String loginMini(String username, String password) throws Exception {
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"));
        String body = objectMapper.writeValueAsString(Map.of("username", username, "password", password));
        MvcResult r = mockMvc.perform(post("/api/mini/auth/dev-login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }

    protected JsonNode json(MvcResult r) throws Exception {
        return objectMapper.readTree(r.getResponse().getContentAsString());
    }
}
