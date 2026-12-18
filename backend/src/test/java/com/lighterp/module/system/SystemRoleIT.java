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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 角色与菜单管理集成测试。
 */
@Transactional
class SystemRoleIT extends BaseIntegrationTest {

    @AfterEach
    void cleanRedis() {
        redisService.deleteQuietly(CacheKeys.loginRate("127.0.0.1"), CacheKeys.loginRate("0:0:0:0:0:0:0:1"),
                CacheKeys.loginFail("admin"), CacheKeys.loginFail("sales"));
    }

    private String admin() throws Exception {
        return login("admin", "admin123");
    }

    @Test
    void roleCrudAndMenus() throws Exception {
        String token = admin();
        mockMvc.perform(get("/api/system/roles").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(5)));
        // 新增
        String create = objectMapper.writeValueAsString(Map.of(
                "roleName", "质检员", "roleCode", "qa", "sort", 9, "status", 1, "remark", "只读质检",
                "menuIds", List.of(1L, 2L, 31L)));
        MvcResult r = mockMvc.perform(post("/api/system/roles").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(create))
                .andExpect(status().isOk()).andReturn();
        long rid = json(r).path("data").asLong();
        // 编码重复（换 roleName 避免触发 @RepeatSubmit 的请求摘要去重）
        String dupCode = objectMapper.writeValueAsString(Map.of(
                "roleName", "质检员二", "roleCode", "qa", "sort", 9, "status", 1));
        mockMvc.perform(post("/api/system/roles").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(dupCode))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("角色编码已存在"));
        // 详情含 menuIds
        mockMvc.perform(get("/api/system/roles/" + rid).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleCode").value("QA"))
                .andExpect(jsonPath("$.data.menuIds.length()").value(3));
        // 修改 + 改权限
        String update = objectMapper.writeValueAsString(Map.of(
                "roleName", "质检主管", "roleCode", "QA", "sort", 8, "status", 1,
                "menuIds", List.of(1L, 31L)));
        mockMvc.perform(put("/api/system/roles/" + rid).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/system/roles/" + rid + "/menus").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.length()").value(2));
        // 分配菜单
        mockMvc.perform(put("/api/system/roles/" + rid + "/menus").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[2,31]}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/system/roles/" + rid).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.menuIds.length()").value(2));
        // 删除
        mockMvc.perform(delete("/api/system/roles/" + rid).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void roleAssignMenusChangesPermissionsOfUserOnNextLogin() throws Exception {
        String token = admin();
        // 角色 5（BOSS）原本无 basic:product:add。临时新增角色并赋权给 sales 用户（事务内）
        jdbcTemplate.update("INSERT INTO sys_role (role_name, role_code, sort, status) VALUES ('测试角色','TEST_ROLE',88,1)");
        Long rid = jdbcTemplate.queryForObject("SELECT id FROM sys_role WHERE role_code='TEST_ROLE'", Long.class);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (3, ?)", rid);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) SELECT ?, id FROM sys_menu WHERE perms='basic:product:add'", rid);

        String sales = login("sales", "123456");
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(sales)))
                .andExpect(jsonPath("$.data.perms").value(org.hamcrest.Matchers.hasItem("basic:product:add")));
        mockMvc.perform(put("/api/system/roles/" + rid + "/menus").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[]}"))
                .andExpect(status().isOk());
        String sales2 = login("sales", "123456");
        mockMvc.perform(get("/api/auth/info").header("Authorization", bearer(sales2)))
                .andExpect(jsonPath("$.data.perms").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("basic:product:add"))));
    }

    @Test
    void roleDeleteGuards() throws Exception {
        String token = admin();
        // ADMIN 角色不可删
        mockMvc.perform(delete("/api/system/roles/1").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("内置超级管理员角色不可删除"));
        // 有用户引用的角色不可删
        mockMvc.perform(delete("/api/system/roles/3").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("该角色下存在用户，无法删除"));
        // ADMIN 角色权限不可修改
        mockMvc.perform(put("/api/system/roles/1/menus").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[1]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("内置超级管理员角色的权限不可修改"));
    }

    @Test
    void menuTreeCrudAndGuards() throws Exception {
        String token = admin();
        mockMvc.perform(get("/api/system/menus/tree").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].children").isArray());
        String create = objectMapper.writeValueAsString(Map.of(
                "parentId", 0, "menuName", "测试目录", "menuType", "M", "path", "/test", "icon", "Star", "sort", 50));
        long mid = json(mockMvc.perform(post("/api/system/menus").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(create)).andExpect(status().isOk()).andReturn()).path("data").asLong();
        String child = objectMapper.writeValueAsString(Map.of(
                "parentId", mid, "menuName", "测试页面", "menuType", "C", "path", "/test/page",
                "component", "test/page/index", "perms", "test:page:list", "sort", 1));
        long cid = json(mockMvc.perform(post("/api/system/menus").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(child)).andExpect(status().isOk()).andReturn()).path("data").asLong();
        // 不能把父菜单挂到子菜单下面
        String badParent = objectMapper.writeValueAsString(Map.of(
                "parentId", cid, "menuName", "测试目录", "menuType", "M", "path", "/test"));
        mockMvc.perform(put("/api/system/menus/" + mid).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(badParent))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("上级菜单不能是自身的子菜单"));
        // 有子菜单不可删
        mockMvc.perform(delete("/api/system/menus/" + mid).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("存在子菜单，无法删除"));
        // 被角色引用不可删（43 = 商品新增按钮，叶子节点且被 ADMIN 角色引用）
        mockMvc.perform(delete("/api/system/menus/43").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("菜单已被角色引用，无法删除"));
        // 删子后删父
        mockMvc.perform(delete("/api/system/menus/" + cid).header("Authorization", bearer(token))).andExpect(status().isOk());
        mockMvc.perform(delete("/api/system/menus/" + mid).header("Authorization", bearer(token))).andExpect(status().isOk());
    }

    @Test
    void logEndpointsAndPermissions() throws Exception {
        String token = admin();
        // 触发一条操作日志（创建角色会记日志）
        mockMvc.perform(post("/api/system/roles").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleName\":\"日志测试\",\"roleCode\":\"LOG_TEST\",\"sort\":1,\"status\":1}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/system/oper-logs").header("Authorization", bearer(token)).param("title", "系统角色"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.list[0].operName").value("admin"))
                .andExpect(jsonPath("$.data.list[0].requestMethod").value("POST"));
        mockMvc.perform(get("/api/system/login-logs").header("Authorization", bearer(token)).param("pageSize", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list").isArray());
        // 清空
        mockMvc.perform(delete("/api/system/oper-logs/clear").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/system/oper-logs").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.total").value(0));
        // 普通用户无权限
        String sales = login("sales", "123456");
        mockMvc.perform(get("/api/system/oper-logs").header("Authorization", bearer(sales))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/system/login-logs").header("Authorization", bearer(sales))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/system/menus/tree").header("Authorization", bearer(sales))).andExpect(status().isForbidden());
    }

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
}
