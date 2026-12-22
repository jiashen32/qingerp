package com.lighterp.module.system;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.module.system.entity.SysLoginLog;
import com.lighterp.module.system.entity.SysUser;
import com.lighterp.module.system.mapper.SysLoginLogMapper;
import com.lighterp.module.system.mapper.SysUserMapper;
import com.lighterp.security.TokenService;
import com.lighterp.support.BaseIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 认证集成测试：验证码、登录、锁定、限流、info、改密、登出、登录日志。
 */
@Transactional
class AuthIT extends BaseIntegrationTest {

    @Autowired
    SysUserMapper userMapper;
    @Autowired
    SysLoginLogMapper loginLogMapper;
    @Autowired
    PasswordEncoder passwordEncoder;
    @Autowired
    TokenService tokenService;
    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanRedis() {
        redisService.deleteQuietly(
                CacheKeys.loginFail("admin"), CacheKeys.loginFail("ghost"), CacheKeys.loginRate("127.0.0.1"),
                CacheKeys.loginFail("temp_auth"), CacheKeys.userTokens(9001L));
    }

    private MvcResult rawLogin(String username, String password, String captchaUuid, String captchaCode) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", username, "password", password,
                "captchaUuid", captchaUuid == null ? "" : captchaUuid,
                "captchaCode", captchaCode == null ? "" : captchaCode));
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private MvcResult loginWithCaptcha(String username, String password) throws Exception {
        String[] c = captcha();
        return rawLogin(username, password, c[0], c[1]);
    }

    @Test
    void captchaReturnsUuidAndPngBase64() throws Exception {
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"));
        mockMvc.perform(get("/api/auth/captcha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.uuid").isNotEmpty())
                .andExpect(jsonPath("$.data.img").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")))
                .andExpect(jsonPath("$.data.img").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("base64,data:image"))));
    }

    @Test
    void captchaIsOneTimeAndWrongCodeRejected() throws Exception {
        String[] c = captcha();
        MvcResult r1 = rawLogin("admin", "admin123", c[0], "zzzz");
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r1).path("msg").asText()).isEqualTo("验证码错误");
        // 同一个 uuid 第二次使用（即使带正确答案）也失败
        MvcResult r2 = rawLogin("admin", "admin123", c[0], c[1]);
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r2).path("msg").asText()).isEqualTo("验证码错误");
    }

    @Test
    void loginSuccessReturnsToken() throws Exception {
        MvcResult r = loginWithCaptcha("admin", "admin123");
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        JsonNode node = json(r);
        assertThat(node.path("data").path("token").asText()).isNotBlank();
        assertThat(node.path("data").path("expiresIn").asLong()).isEqualTo(7200);
    }

    @Test
    void wrongPasswordAndUnknownUserReturnSameMessage() throws Exception {
        MvcResult r1 = loginWithCaptcha("admin", "wrong-pass");
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r1).path("msg").asText()).isEqualTo("用户名或密码错误");
        MvcResult r2 = loginWithCaptcha("ghost-user", "whatever1");
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r2).path("msg").asText()).isEqualTo("用户名或密码错误");
    }

    @Test
    void fiveFailuresLockAccountEvenWithCorrectPassword() throws Exception {
        redisService.deleteQuietly(CacheKeys.loginFail("admin"), CacheKeys.loginRate("127.0.0.1"));
        for (int i = 0; i < 5; i++) {
            redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"));
            MvcResult r = loginWithCaptcha("admin", "bad-pass-" + i);
            assertThat(r.getResponse().getStatus()).isEqualTo(400);
        }
        MvcResult locked = loginWithCaptcha("admin", "admin123");
        assertThat(locked.getResponse().getStatus()).isEqualTo(423);
        assertThat(json(locked).path("msg").asText()).contains("密码错误次数过多");
    }

    @Test
    void disabledUserCannotLogin() throws Exception {
        SysUser u = new SysUser();
        u.setUsername("temp_auth");
        u.setPassword(passwordEncoder.encode("123456"));
        u.setNickname("临时");
        u.setStatus(0);
        u.setDeleted(0);
        userMapper.insert(u);
        MvcResult r = loginWithCaptcha("temp_auth", "123456");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r).path("msg").asText()).isEqualTo("账号已停用");
    }

    @Test
    void infoRequiresTokenAndReturnsUserPermsMenus() throws Exception {
        mockMvc.perform(get("/api/auth/info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
        String token = login("admin", "admin123");
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.username").value("admin"))
                .andExpect(jsonPath("$.data.roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$.data.perms").isArray())
                .andExpect(jsonPath("$.data.perms").value(org.hamcrest.Matchers.hasItem("system:user:list")))
                .andExpect(jsonPath("$.data.menus").isArray())
                .andExpect(jsonPath("$.data.menus[?(@.name=='系统管理')]").exists())
                .andExpect(jsonPath("$.data.user.password").doesNotExist());
    }

    @Test
    void updatePasswordOldWrongThenSuccessRevokesTokens() throws Exception {
        SysUser u = new SysUser();
        u.setUsername("temp_auth");
        u.setPassword(passwordEncoder.encode("123456"));
        u.setNickname("临时");
        u.setStatus(1);
        u.setDeleted(0);
        userMapper.insert(u);
        String token = login("temp_auth", "123456");
        String bodyBad = objectMapper.writeValueAsString(Map.of("oldPassword", "bad", "newPassword", "abcdef"));
        mockMvc.perform(put("/api/auth/password").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(bodyBad))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("原密码错误"));
        String bodyOk = objectMapper.writeValueAsString(Map.of("oldPassword", "123456", "newPassword", "abcdef"));
        mockMvc.perform(put("/api/auth/password").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(bodyOk))
                .andExpect(status().isOk());
        // 旧 token 失效
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized());
        // 新密码可登录
        MvcResult r = loginWithCaptcha("temp_auth", "abcdef");
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        // 短密码校验
        String token2 = json(r).path("data").path("token").asText();
        String shortBody = objectMapper.writeValueAsString(Map.of("oldPassword", "abcdef", "newPassword", "123"));
        mockMvc.perform(put("/api/auth/password").header("Authorization", bearer(token2))
                        .contentType(MediaType.APPLICATION_JSON).content(shortBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logoutRevokesToken() throws Exception {
        String token = login("sales", "123456");
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(token))).andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/logout").header("Authorization", bearer(token))).andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
    }

    @Test
    void tamperedTokenRejected() throws Exception {
        String token = login("sales", "123456");
        String bad = token.substring(0, token.length() - 4) + "AAAA";
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(bad))).andExpect(status().isUnauthorized());
    }

    @Test
    void loginLogRecordsSuccessAndFailure() throws Exception {
        loginWithCaptcha("ghost-xyz", "bad");
        login("admin", "admin123");
        long fail = loginLogMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysLoginLog>()
                .eq(SysLoginLog::getUsername, "ghost-xyz").eq(SysLoginLog::getStatus, 1));
        long ok = loginLogMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysLoginLog>()
                .eq(SysLoginLog::getUsername, "admin").eq(SysLoginLog::getStatus, 0));
        assertThat(fail).isGreaterThanOrEqualTo(1);
        assertThat(ok).isGreaterThanOrEqualTo(1);
    }

    @Test
    void loginRateLimitedAfter20Requests() throws Exception {
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"));
        for (int i = 0; i < 20; i++) {
            MvcResult r = rawLogin("nobody", "x", "u-" + UUID.randomUUID(), "c");
            assertThat(r.getResponse().getStatus()).isNotEqualTo(429);
        }
        MvcResult r = rawLogin("nobody", "x", "u-xx", "c");
        assertThat(r.getResponse().getStatus()).isEqualTo(429);
        assertThat(json(r).path("msg").asText()).contains("请求过于频繁");
    }

    @Test
    void forgedForwardedHeaderCannotBypassRateLimitNorPolluteLoginLog() throws Exception {
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"));
        String body = objectMapper.writeValueAsString(Map.of(
                "username", "spoof-user", "password", "x",
                "captchaUuid", "u-spoof", "captchaCode", "c"));
        // 每次伪造不同的 X-Forwarded-For：仍应按真实来源（MockMvc 为 127.0.0.1）累计限流
        for (int i = 0; i < 20; i++) {
            MvcResult r = mockMvc.perform(post("/api/auth/login")
                    .header("X-Forwarded-For", "10.0.0." + i)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
            assertThat(r.getResponse().getStatus()).isNotEqualTo(429);
        }
        MvcResult blocked = mockMvc.perform(post("/api/auth/login")
                .header("X-Forwarded-For", "10.9.9.9")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        assertThat(blocked.getResponse().getStatus()).isEqualTo(429);
        // 登录日志记录真实来源，而非伪造的 X-Forwarded-For
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                .header("X-Forwarded-For", "203.0.113.7")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        assertThat(r.getResponse().getStatus()).isEqualTo(429);
        // 用正确验证码 + 错误密码走到写登录日志分支，验证日志 IP 为真实来源而非伪造的 X-Forwarded-For
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"));
        String[] c2 = captcha();
        String body2 = objectMapper.writeValueAsString(Map.of(
                "username", "spoof-user2", "password", "x",
                "captchaUuid", c2[0], "captchaCode", c2[1]));
        mockMvc.perform(post("/api/auth/login")
                .header("X-Forwarded-For", "203.0.113.7")
                .contentType(MediaType.APPLICATION_JSON).content(body2)).andReturn();
        SysLoginLog row = loginLogMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysLoginLog>()
                .eq(SysLoginLog::getUsername, "spoof-user2").last("LIMIT 1"));
        assertThat(row).isNotNull();
        assertThat(row.getIp()).isEqualTo("127.0.0.1");
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"), CacheKeys.loginFail("spoof-user2"));
        // 操作日志同样记录真实来源 IP
        String admin = login("admin", "admin123");
        String catName = "XFF分类" + System.nanoTime();
        mockMvc.perform(post("/api/basic/categories")
                        .header("Authorization", bearer(admin))
                        .header("X-Forwarded-For", "198.51.100.9")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("parentId", 0, "name", catName, "sort", 1, "status", 1))))
                .andExpect(status().isOk());
        Map<String, Object> oper = jdbcTemplate.queryForMap(
                "SELECT oper_ip FROM sys_oper_log WHERE title = '商品分类' AND oper_param LIKE ? ORDER BY id DESC LIMIT 1",
                "%" + catName + "%");
        assertThat(oper.get("oper_ip")).isEqualTo("127.0.0.1");
    }

}
