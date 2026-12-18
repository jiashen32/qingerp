package com.lighterp.module.system;

import com.lighterp.common.CacheKeys;
import com.lighterp.support.BaseIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用户管理集成测试：CRUD、分配角色、重置密码、启停、保护规则、权限。
 */
@Transactional
class SystemUserIT extends BaseIntegrationTest {

    @AfterEach
    void cleanRedis() {
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"), CacheKeys.loginFail("newuser01"),
                CacheKeys.loginFail("admin"), CacheKeys.loginFail("sales"));
    }

    private String adminToken() throws Exception {
        return login("admin", "admin123");
    }

    @Test
    void pageAndKeywordSearch() throws Exception {
        String token = adminToken();
        mockMvc.perform(get("/api/system/users").header("Authorization", bearer(token))
                        .param("pageNum", "1").param("pageSize", "10").param("keyword", "sales"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.list[0].username").value("sales"))
                .andExpect(jsonPath("$.data.list[0].hasOpenid").isBoolean())
                .andExpect(jsonPath("$.data.list[0].password").doesNotExist());
    }

    @Test
    void createUpdateAssignRolesResetPasswordLogin() throws Exception {
        String token = adminToken();
        String create = objectMapper.writeValueAsString(Map.of(
                "username", "newuser01", "password", "abc123", "nickname", "新用户",
                "phone", "13811112222", "email", "new@x.com", "status", 1, "roleIds", List.of(3L)));
        MvcResult r = mockMvc.perform(post("/api/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(create))
                .andExpect(status().isOk()).andReturn();
        long id = json(r).path("data").asLong();
        // 重复用户名
        mockMvc.perform(post("/api/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(create))
                .andExpect(status().is4xxClientError());
        // 新用户可登录
        String newToken = login("newuser01", "abc123");
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(newToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("SALES"));
        // 修改昵称与角色
        String update = objectMapper.writeValueAsString(Map.of(
                "username", "newuser01", "nickname", "改名用户", "phone", "13811113333",
                "status", 1, "roleIds", List.of(4L)));
        mockMvc.perform(put("/api/system/users/" + id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/system/users/" + id).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.nickname").value("改名用户"))
                .andExpect(jsonPath("$.data.roleCodes[0]").value("WAREHOUSE"));
        // 重置密码为 123456 且旧 token 失效
        mockMvc.perform(put("/api/system/users/" + id + "/reset-password").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(newToken)))
                .andExpect(status().isUnauthorized());
        String after = login("newuser01", "123456");
        assertThat(after).isNotBlank();
    }

    @Test
    void createValidationAndDefaultPassword() throws Exception {
        String token = adminToken();
        String noPwd = objectMapper.writeValueAsString(Map.of("username", "newuser02", "nickname", "无密码"));
        mockMvc.perform(post("/api/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(noPwd))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("密码不能为空"));
        String shortPwd = objectMapper.writeValueAsString(Map.of("username", "newuser02", "password", "123", "nickname", "短密码"));
        mockMvc.perform(post("/api/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(shortPwd))
                .andExpect(status().isBadRequest());
        String noNick = objectMapper.writeValueAsString(Map.of("username", "newuser02", "password", "123456"));
        mockMvc.perform(post("/api/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(noNick))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("昵称不能为空"));
    }

    @Test
    void disableUserRevokesTokenAndBlocksLogin() throws Exception {
        String token = adminToken();
        String create = objectMapper.writeValueAsString(Map.of(
                "username", "newuser01", "password", "abc123", "nickname", "待停用", "status", 1, "roleIds", List.of(3L)));
        long id = json(mockMvc.perform(post("/api/system/users").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(create)).andExpect(status().isOk()).andReturn()).path("data").asLong();
        String newToken = login("newuser01", "abc123");
        mockMvc.perform(put("/api/system/users/" + id + "/status").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(newToken)))
                .andExpect(status().isUnauthorized());
        String[] c = captcha();
        String body = objectMapper.writeValueAsString(Map.of("username", "newuser01", "password", "abc123",
                "captchaUuid", c[0], "captchaCode", c[1]));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("账号已停用"));
    }

    @Test
    void protectionsForAdminAndSelf() throws Exception {
        String token = adminToken();
        // 删除 admin
        mockMvc.perform(delete("/api/system/users/1").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("内置管理员不可删除"));
        // 停用 admin
        mockMvc.perform(put("/api/system/users/1/status").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("内置管理员不可停用"));
        // 删除自己（admin 即当前用户，已被上面规则拦住；用另一个管理员账号不可行 → 验证 sales 不能调用）
        String salesToken = login("sales", "123456");
        mockMvc.perform(get("/api/system/users").header("Authorization", bearer(salesToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/system/users").header("Authorization", bearer(salesToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"hack\",\"password\":\"123456\",\"nickname\":\"h\"}"))
                .andExpect(status().isForbidden());
        // 无 token
        mockMvc.perform(get("/api/system/users")).andExpect(status().isUnauthorized());
        // ADMIN 角色不可改
        String roles = objectMapper.writeValueAsString(Map.of("ids", List.of(2L)));
        mockMvc.perform(put("/api/system/users/1/roles").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(roles))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("内置管理员的角色不可修改"));
    }

    @Test
    void selfDeleteGuard() throws Exception {
        // 建一个拥有 system:user:delete 的临时用户？不必要：直接验证 admin 删除自己返回「内置管理员不可删除」优先；
        // 这里验证普通用户删除自己 → 400「不能删除当前登录用户」
        String token = adminToken();
        String create = objectMapper.writeValueAsString(Map.of(
                "username", "newuser01", "password", "abc123", "nickname", "自删", "status", 1, "roleIds", List.of(2L)));
        long id = json(mockMvc.perform(post("/api/system/users").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(create)).andExpect(status().isOk()).andReturn()).path("data").asLong();
        // 给该用户临时授予用户管理权限：把角色 2 的菜单加上? 不修改共享种子数据（事务回滚内可以改）
        jdbcAddUserPerms(id);
        String selfToken = login("newuser01", "abc123");
        mockMvc.perform(delete("/api/system/users/" + id).header("Authorization", bearer(selfToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("不能删除当前登录用户"));
    }

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private void jdbcAddUserPerms(long userId) {
        // 创建一个临时角色并赋予 system:user:delete/list，绑定到用户
        jdbcTemplate.update("INSERT INTO sys_role (role_name, role_code, sort, status) VALUES ('临时管理员','TEMP_ADMIN',99,1)");
        Long roleId = jdbcTemplate.queryForObject("SELECT id FROM sys_role WHERE role_code='TEMP_ADMIN'", Long.class);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) SELECT ?, id FROM sys_menu WHERE perms IN ('system:user:list','system:user:delete')", roleId);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", userId, roleId);
    }
}
