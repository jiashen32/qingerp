package com.lighterp.module.miniapp;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 小程序多角色权限集成测试：WAREHOUSE / SALES / BOSS / PURCHASER / ADMIN 各接口 200/403，
 * 无 token 401，主数据权限点隔离、单据作废权限与盘点单不可作废（400）。
 */
@Transactional
class MiniPermissionIT extends ErpBaseIT {

    @AfterEach
    void cleanRedis() {
        clearRepeat();
        redisService.deleteQuietly(CacheKeys.loginFail("admin"), CacheKeys.loginFail("purchaser"),
                CacheKeys.loginFail("sales"), CacheKeys.loginFail("warehouse"), CacheKeys.loginFail("boss"),
                CacheKeys.loginRate("127.0.0.1"), CacheKeys.brief(), CacheKeys.dashboard());
    }

    private Map<String, Object> item(long productId, String qty, String price) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal(qty));
        it.put("price", new BigDecimal(price));
        return it;
    }

    private Map<String, Object> scanBody(long spId, long whId, Map<String, Object> item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("supplierId", spId);
        m.put("warehouseId", whId);
        m.put("items", List.of(item));
        return m;
    }

    private Map<String, Object> saleBody(long cusId, long whId, Map<String, Object> item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerId", cusId);
        m.put("warehouseId", whId);
        m.put("items", List.of(item));
        return m;
    }

    private MvcResult rawPost(String token, String url, Object body) throws Exception {
        clearRepeat();
        return mockMvc.perform(post(url).header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(jsonOf(body))).andReturn();
    }

    @Test
    void rolePermissionsForScanSaleAndVoid() throws Exception {
        String admin = admin();
        long wh = createWarehouse(admin, uniq("PWH"), "权限测试仓");
        long sp = createSupplier(admin, uniq("PSP"), "权限供应商");
        long cus = createCustomer(admin, uniq("PCUS"), "权限客户");
        long pA = createProduct(admin, uniq("PSKU-A"), "权限商品A", "10", "15", "0", "0");
        long pB = createProduct(admin, uniq("PSKU-B"), "权限商品B", "10", "15", "0", "0");
        String warehouse = loginMini("warehouse", "123456");
        String sales = loginMini("sales", "123456");

        // SALES 调 scan/in → 403
        MvcResult r1 = rawPost(sales, "/api/mini/scan/in", scanBody(sp, wh, item(pA, "1", "10")));
        assertThat(r1.getResponse().getStatus()).isEqualTo(403);
        assertThat(stockQty(wh, pA)).isEqualByComparingTo("0");

        // WAREHOUSE 调 scan/in → 200
        JsonNode in = postOk(warehouse, "/api/mini/scan/in", scanBody(sp, wh, item(pA, "10", "10")));
        assertThat(in.path("orderNo").asText()).startsWith("CG");
        assertThat(stockQty(wh, pA)).isEqualByComparingTo("10");

        // WAREHOUSE 调 sale-orders → 403
        MvcResult r2 = rawPost(warehouse, "/api/mini/sale-orders", saleBody(cus, wh, item(pB, "1", "15")));
        assertThat(r2.getResponse().getStatus()).isEqualTo(403);

        // WAREHOUSE 再入库 pB 5 件；SALES 调 sale-orders → 200
        postOk(warehouse, "/api/mini/scan/in", scanBody(sp, wh, item(pB, "5", "10")));
        JsonNode so = postOk(sales, "/api/mini/sale-orders", saleBody(cus, wh, item(pB, "1", "15")));
        assertThat(so.path("orderNo").asText()).startsWith("XS");
        assertThat(stockQty(wh, pB)).isEqualByComparingTo("4");

        // SALES 调作废（无 mini:order:void）→ 403
        clearRepeat();
        MvcResult r3 = mockMvc.perform(post("/api/mini/orders/stock/1/void")
                .header("Authorization", bearer(sales))).andReturn();
        assertThat(r3.getResponse().getStatus()).isEqualTo(403);

        // WAREHOUSE 作废盘点单 → 400「盘点单不支持作废」
        clearRepeat();
        MvcResult r4 = mockMvc.perform(post("/api/mini/orders/check/999999/void")
                .header("Authorization", bearer(warehouse))).andReturn();
        assertThat(r4.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r4).path("msg").asText()).isEqualTo("盘点单不支持作废");

        // WAREHOUSE 作废采购单 → 200 并库存回冲
        long purId = in.path("id").asLong();
        clearRepeat();
        mockMvc.perform(post("/api/mini/orders/purchase/" + purId + "/void")
                .header("Authorization", bearer(warehouse))).andExpect(status().isOk());
        assertThat(stockQty(wh, pA)).isEqualByComparingTo("0");
    }

    @Test
    void bossReportPurchaserStockSalesChecksAndAnonymous() throws Exception {
        String boss = loginMini("boss", "123456");
        String sales = loginMini("sales", "123456");
        String purchaser = loginMini("purchaser", "123456");
        String warehouse = loginMini("warehouse", "123456");

        // BOSS 调 brief → 200
        redisService.deleteQuietly(CacheKeys.brief());
        JsonNode brief = getOk(boss, "/api/mini/report/brief");
        assertThat(brief.has("todaySales")).isTrue();
        assertThat(brief.path("weekTrend").size()).isEqualTo(7);
        // SALES / PURCHASER / WAREHOUSE 调 brief → 403
        mockMvc.perform(authGet("/api/mini/report/brief", sales)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/mini/report/brief", purchaser)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/mini/report/brief", warehouse)).andExpect(status().isForbidden());

        // PURCHASER 有 mini:stock:view / mini:order:view → stocks、orders 200
        mockMvc.perform(authGet("/api/mini/stocks", purchaser)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/mini/orders?bizGroup=purchase", purchaser)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/mini/home", purchaser)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/mini/profile", purchaser)).andExpect(status().isOk());

        // 无相应权限 → 403
        Map<String, Object> validScan = scanBody(1L, 1L, item(1L, "1", "1"));
        Map<String, Object> validSale = saleBody(1L, 1L, item(1L, "1", "1"));
        assertThat(rawPost(purchaser, "/api/mini/scan/in", validScan).getResponse().getStatus()).isEqualTo(403);
        assertThat(rawPost(boss, "/api/mini/scan/in", validScan).getResponse().getStatus()).isEqualTo(403);
        assertThat(rawPost(boss, "/api/mini/sale-orders", validSale).getResponse().getStatus()).isEqualTo(403);
        assertThat(rawPost(sales, "/api/mini/sale-orders", validSale).getResponse().getStatus()).isNotEqualTo(403);
        assertThat(rawPost(warehouse, "/api/mini/sale-orders", validSale).getResponse().getStatus()).isEqualTo(403);
        // 盘点：仅 mini:check:do
        mockMvc.perform(authGet("/api/mini/checks", sales)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/mini/checks", boss)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/mini/checks", warehouse)).andExpect(status().isOk());
        // 作废：仅 mini:order:void
        clearRepeat();
        mockMvc.perform(post("/api/mini/orders/purchase/1/void").header("Authorization", bearer(boss)))
                .andExpect(status().isForbidden());

        // 无 token → 401
        mockMvc.perform(get("/api/mini/stocks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/mini/home")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/mini/report/brief")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/mini/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/mini/scan/in").contentType(MediaType.APPLICATION_JSON).content(jsonOf(validScan)))
                .andExpect(status().isUnauthorized());

        // ADMIN 通配：小程序接口全部可用
        String adminToken = loginMini("admin", "admin123");
        mockMvc.perform(authGet("/api/mini/report/brief", adminToken)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/mini/checks", adminToken)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/mini/stocks", adminToken)).andExpect(status().isOk());
    }
}
