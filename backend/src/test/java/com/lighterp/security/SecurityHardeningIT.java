package com.lighterp.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 安全加固集成测试（任务 17 安全审查补充用例）：
 * 超大分页/非法页码钳制、存储型 XSS 载荷按 JSON 原样返回且响应类型非 HTML、
 * IDOR（无功能权限直接按 ID 访问他人单据 → 403）、管理端接口越权 403 / 未登录 401、
 * LIKE 注入字符不产生 SQL 错误或越权读取。
 */
@Transactional
class SecurityHardeningIT extends ErpBaseIT {

    @Test
    void oversizedPageSizeIsClampedAndNegativePageNormalized() throws Exception {
        String token = admin();
        MvcResult r = mockMvc.perform(authGet("/api/basic/products?pageNum=-5&pageSize=9999", token))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = json(r).path("data");
        assertThat(data.path("pageNum").asInt()).isEqualTo(1);
        assertThat(data.path("pageSize").asInt()).isEqualTo(100);
    }

    @Test
    void storedXssPayloadIsStoredAsPlainTextAndReturnedAsJson() throws Exception {
        String token = admin();
        String payload = "<script>alert('xss')</script><img src=x onerror=alert(1)>";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("skuNo", uniq("XSS-SKU"));
        body.put("name", payload);
        body.put("spec", payload);
        body.put("unit", "件");
        body.put("purchasePrice", 1);
        body.put("salePrice", 2);
        body.put("minStock", 0);
        body.put("maxStock", 10);
        body.put("status", 1);
        long id = postOk(token, "/api/basic/products", body).asLong();

        MvcResult r = mockMvc.perform(authGet("/api/basic/products/" + id, token))
                .andExpect(status().isOk()).andReturn();
        // 接口按 JSON 返回原文（前端 Vue 插值自动转义，且项目无 v-html）；Content-Type 非 text/html，不会被浏览器当作页面执行
        assertThat(r.getResponse().getContentType()).contains(MediaType.APPLICATION_JSON_VALUE);
        assertThat(json(r).path("data").path("name").asText()).isEqualTo(payload);
    }

    @Test
    void adminEndpointsRejectNonAdminAndAnonymous() throws Exception {
        String sales = login("sales", "123456");
        String[] adminUrls = {
                "/api/system/users", "/api/system/roles", "/api/system/menus/tree",
                "/api/system/oper-logs", "/api/system/login-logs"
        };
        for (String url : adminUrls) {
            mockMvc.perform(authGet(url, sales)).andExpect(status().isForbidden());
            mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void idorDirectIdAccessWithoutFunctionalPermissionIsForbidden() throws Exception {
        String admin = admin();
        long customer = createCustomer(admin, uniq("IDOR-C"), "IDOR 客户");
        long warehouse = createWarehouse(admin, uniq("IDOR-W"), "IDOR 仓库");
        long product = createProduct(admin, uniq("IDOR-P"), "IDOR 商品", "10", "15", "0", "0");
        stockIn(warehouse, product, "5", "10");
        Map<String, Object> order = new LinkedHashMap<>();
        order.put("customerId", customer);
        order.put("warehouseId", warehouse);
        order.put("orderDate", java.time.LocalDate.now().toString());
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("productId", product);
        item.put("qty", new java.math.BigDecimal("1"));
        item.put("price", new java.math.BigDecimal("15"));
        order.put("items", java.util.List.of(item));
        long orderId = postOk(admin, "/api/sales/orders", order).asLong();

        // purchaser 角色无 sales:order:query：即使猜到真实 ID 也 403（不泄露单据是否存在）
        String purchaser = login("purchaser", "123456");
        mockMvc.perform(authGet("/api/sales/orders/" + orderId, purchaser)).andExpect(status().isForbidden());
        // 不存在的 ID 对无权限用户同样 403，不暴露存在性
        mockMvc.perform(authGet("/api/sales/orders/999999999", purchaser)).andExpect(status().isForbidden());
        // 有权限的 sales 访问不存在 ID → 404；无权访问管理端导出细节同理
        String sales = login("sales", "123456");
        mockMvc.perform(authGet("/api/sales/orders/999999999", sales)).andExpect(status().isNotFound());
    }

    @Test
    void sqlInjectionCharactersInKeywordAreTreatedAsLiterals() throws Exception {
        String token = admin();
        String payload = "' OR 1=1 -- ";
        MvcResult r = mockMvc.perform(get("/api/basic/products")
                        .param("keyword", payload)
                        .param("pageSize", "5")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        // 关键字被参数化并转义 % _，不会改变 WHERE 语义导致全表返回
        JsonNode data = json(r).path("data");
        assertThat(data.path("total").asLong()).isZero();
        assertThat(data.path("list").size()).isZero();
    }
}
