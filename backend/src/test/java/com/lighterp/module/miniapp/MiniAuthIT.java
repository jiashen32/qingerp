package com.lighterp.module.miniapp;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 小程序认证集成测试：dev-login、微信登录/bindTicket 绑定、profile、解绑、改密、登出。
 * 说明：bindTicket、登录失败计数、token 均写入 Redis，测试事务只回滚数据库，故 @AfterEach 需清理 Redis key。
 */
@Transactional
class MiniAuthIT extends ErpBaseIT {

    @BeforeEach
    void cleanBefore() {
        redisService.deleteQuietly(CacheKeys.warehouses(), CacheKeys.brief(), CacheKeys.dashboard(),
                CacheKeys.loginFail("warehouse"), CacheKeys.loginFail("sales"), CacheKeys.loginFail("boss"),
                CacheKeys.loginFail("admin"), CacheKeys.loginFail("ghost_mini"));
    }

    @AfterEach
    void cleanRedis() {
        redisService.deleteQuietly(CacheKeys.loginFail("warehouse"), CacheKeys.loginFail("sales"),
                CacheKeys.loginFail("boss"), CacheKeys.loginFail("admin"), CacheKeys.loginFail("ghost_mini"),
                CacheKeys.loginRate("127.0.0.1"));
        var keys = redisService.template().keys(CacheKeys.PREFIX + "auth:bind:*");
        if (keys != null && !keys.isEmpty()) {
            redisService.template().delete(keys);
        }
    }

    @Test
    void devLoginRejectsWrongPasswordOrUnknownUser() throws Exception {
        MvcResult bad = postNoAuth("/api/mini/auth/dev-login", Map.of("username", "warehouse", "password", "wrong-pass"));
        assertThat(bad.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(bad).path("msg").asText()).isEqualTo("用户名或密码错误");

        MvcResult ghost = postNoAuth("/api/mini/auth/dev-login", Map.of("username", "ghost_mini", "password", "whatever"));
        assertThat(ghost.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(ghost).path("msg").asText()).isEqualTo("用户名或密码错误");

        // 缺少参数 → 400
        MvcResult missing = postNoAuth("/api/mini/auth/dev-login", Map.of("username", "warehouse"));
        assertThat(missing.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void devLoginReturnsTokenUserPermsAndProfile() throws Exception {
        MvcResult r = postNoAuth("/api/mini/auth/dev-login", Map.of("username", "warehouse", "password", "123456"));
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        JsonNode d = json(r).path("data");
        String token = d.path("token").asText();
        assertThat(token).isNotBlank();
        assertThat(d.path("expiresIn").asLong()).isGreaterThan(0L);
        assertThat(d.path("needBind").asBoolean()).isFalse();
        assertThat(d.path("user").path("username").asText()).isEqualTo("warehouse");
        assertThat(d.path("user").path("nickname").asText()).isEqualTo("仓管员小仓");
        assertThat(d.path("roles").isArray()).isTrue();
        assertThat(d.path("roles").toString()).contains("WAREHOUSE");
        assertThat(d.path("perms").toString()).contains("mini:stock:scan").contains("mini:check:do");
        // 不泄露密码哈希
        assertThat(d.path("user").has("password")).isFalse();

        // profile：用户、角色、权限、默认仓库
        mockMvc.perform(authGet("/api/mini/profile", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.username").value("warehouse"))
                .andExpect(jsonPath("$.data.roleCodes[0]").value("WAREHOUSE"))
                .andExpect(jsonPath("$.data.perms").value(hasItem("mini:stock:scan")))
                .andExpect(jsonPath("$.data.warehouseDefaultId").value(1))
                .andExpect(jsonPath("$.data.warehouseDefault.name").value("主仓库"));
    }

    @Test
    void wxLoginBindFlowProfileAndUnbind() throws Exception {
        String deviceId = uniq("dev");
        // 首次登录：未绑定 → needBind + bindTicket
        MvcResult first = postNoAuth("/api/mini/auth/login", Map.of("code", "mock-code", "deviceId", deviceId));
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        JsonNode d1 = json(first).path("data");
        assertThat(d1.path("needBind").asBoolean()).isTrue();
        String ticket = d1.path("bindTicket").asText();
        assertThat(ticket).isNotBlank();

        // 绑定错误密码 → 400，ticket 仍可用
        MvcResult wrong = postNoAuth("/api/mini/auth/bind",
                Map.of("bindTicket", ticket, "username", "warehouse", "password", "bad-pass"));
        assertThat(wrong.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(wrong).path("msg").asText()).isEqualTo("用户名或密码错误");

        // 绑定正确账号 → token + user + roles + perms
        MvcResult bind = postNoAuth("/api/mini/auth/bind",
                Map.of("bindTicket", ticket, "username", "warehouse", "password", "123456"));
        assertThat(bind.getResponse().getStatus()).isEqualTo(200);
        JsonNode db = json(bind).path("data");
        String token = db.path("token").asText();
        assertThat(token).isNotBlank();
        assertThat(db.path("user").path("username").asText()).isEqualTo("warehouse");
        assertThat(db.path("roles").toString()).contains("WAREHOUSE");
        assertThat(db.path("perms").toString()).contains("mini:stock:scan");

        // 同 ticket 再用 → 400（绑定凭证已消费）
        MvcResult reuse = postNoAuth("/api/mini/auth/bind",
                Map.of("bindTicket", ticket, "username", "warehouse", "password", "123456"));
        assertThat(reuse.getResponse().getStatus()).isEqualTo(400);

        // 已绑定用户再次 login（同 deviceId）→ 直接 token
        MvcResult again = postNoAuth("/api/mini/auth/login", Map.of("code", "mock-code", "deviceId", deviceId));
        assertThat(again.getResponse().getStatus()).isEqualTo(200);
        JsonNode d2 = json(again).path("data");
        assertThat(d2.path("needBind").asBoolean()).isFalse();
        assertThat(d2.path("token").asText()).isNotBlank();
        assertThat(d2.path("user").path("username").asText()).isEqualTo("warehouse");

        // profile 返回角色/权限/默认仓库
        mockMvc.perform(authGet("/api/mini/profile", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleCodes[0]").value("WAREHOUSE"))
                .andExpect(jsonPath("$.data.perms").value(hasItem("mini:check:do")))
                .andExpect(jsonPath("$.data.warehouseDefaultId").value(1))
                .andExpect(jsonPath("$.data.warehouseDefault.code").value("WH001"));

        // 解绑后再次 login → needBind
        mockMvc.perform(post("/api/mini/auth/unbind").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        MvcResult afterUnbind = postNoAuth("/api/mini/auth/login", Map.of("code", "mock-code", "deviceId", deviceId));
        assertThat(afterUnbind.getResponse().getStatus()).isEqualTo(200);
        JsonNode d3 = json(afterUnbind).path("data");
        assertThat(d3.path("needBind").asBoolean()).isTrue();
        assertThat(d3.path("bindTicket").asText()).isNotBlank();
    }

    @Test
    void bindRejectsExpiredTicketAndOpenidBoundToAnotherUser() throws Exception {
        // 无效 ticket → 400
        MvcResult bad = postNoAuth("/api/mini/auth/bind",
                Map.of("bindTicket", "no-such-ticket", "username", "warehouse", "password", "123456"));
        assertThat(bad.getResponse().getStatus()).isEqualTo(400);

        // 同一微信 openid 已被 sales 占用 → 绑定 warehouse 时拒绝
        String deviceId = uniq("dev");
        MvcResult first = postNoAuth("/api/mini/auth/login", Map.of("code", "mock-code", "deviceId", deviceId));
        String ticket = json(first).path("data").path("bindTicket").asText();
        assertThat(ticket).isNotBlank();
        jdbcTemplate.update("UPDATE sys_user SET openid = ? WHERE username = 'sales'", "mock_" + deviceId);

        MvcResult conflict = postNoAuth("/api/mini/auth/bind",
                Map.of("bindTicket", ticket, "username", "warehouse", "password", "123456"));
        assertThat(conflict.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(conflict).path("msg").asText()).isEqualTo("该微信已绑定其他账号");
    }

    @Test
    void passwordChangeRevokesTokensAndSwitchesPassword() throws Exception {
        String token = loginMini("sales", "123456");
        // 原密码错误
        MvcResult bad = putRaw(token, "/api/mini/auth/password",
                Map.of("oldPassword", "bad-pass", "newPassword", "newpass123"));
        assertThat(bad.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(bad).path("msg").asText()).isEqualTo("原密码错误");
        // 新旧相同
        MvcResult same = putRaw(token, "/api/mini/auth/password",
                Map.of("oldPassword", "123456", "newPassword", "123456"));
        assertThat(same.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(same).path("msg").asText()).isEqualTo("新密码不能与原密码相同");
        // 新密码过短 → 400
        MvcResult shortPwd = putRaw(token, "/api/mini/auth/password",
                Map.of("oldPassword", "123456", "newPassword", "123"));
        assertThat(shortPwd.getResponse().getStatus()).isEqualTo(400);

        // 改密成功
        mockMvc.perform(put("/api/mini/auth/password").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonOf(Map.of("oldPassword", "123456", "newPassword", "newpass123"))))
                .andExpect(status().isOk());

        // 旧 token 失效 → 401
        mockMvc.perform(authGet("/api/mini/profile", token)).andExpect(status().isUnauthorized());
        // 旧密码 dev-login → 400
        MvcResult oldPwd = postNoAuth("/api/mini/auth/dev-login", Map.of("username", "sales", "password", "123456"));
        assertThat(oldPwd.getResponse().getStatus()).isEqualTo(400);
        // 新密码成功
        MvcResult newPwd = postNoAuth("/api/mini/auth/dev-login", Map.of("username", "sales", "password", "newpass123"));
        assertThat(newPwd.getResponse().getStatus()).isEqualTo(200);
        assertThat(json(newPwd).path("data").path("token").asText()).isNotBlank();
    }

    @Test
    void logoutRevokesTokenAndProtectedApisRequireAuth() throws Exception {
        // 无 token → 401
        mockMvc.perform(get("/api/mini/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/mini/home")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/mini/stocks")).andExpect(status().isUnauthorized());

        String token = loginMini("boss", "123456");
        mockMvc.perform(authGet("/api/mini/profile", token)).andExpect(status().isOk());
        mockMvc.perform(post("/api/mini/auth/logout").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(authGet("/api/mini/profile", token)).andExpect(status().isUnauthorized());
    }
}
