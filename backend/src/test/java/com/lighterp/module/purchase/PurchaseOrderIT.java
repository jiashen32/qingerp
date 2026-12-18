package com.lighterp.module.purchase;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.enums.BizType;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 采购入库单集成测试：草稿、审核入库、作废冲销、付款、删除、权限。
 */
@Transactional
class PurchaseOrderIT extends ErpBaseIT {

    private long supplier;
    private long warehouse;
    private long productA;
    private long productB;

    private void seed(String token) throws Exception {
        supplier = createSupplier(token, uniq("SUP"), "测试供应商");
        warehouse = createWarehouse(token, uniq("WH"), "测试仓库");
        productA = createProduct(token, uniq("SKU-A"), "测试商品A", "10", "15", "0", "0");
        productB = createProduct(token, uniq("SKU-B"), "测试商品B", "20", "30", "0", "0");
    }

    private Map<String, Object> orderBody(long spId, long whId, String date, String... items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("supplierId", spId);
        m.put("warehouseId", whId);
        m.put("orderDate", date);
        m.put("remark", "测试采购单");
        List<Map<String, Object>> list = new java.util.ArrayList<>();
        for (String s : items) {
            String[] p = s.split(",");
            Map<String, Object> it = new LinkedHashMap<>();
            it.put("productId", Long.parseLong(p[0]));
            it.put("qty", new BigDecimal(p[1]));
            it.put("price", new BigDecimal(p[2]));
            list.add(it);
        }
        m.put("items", list);
        return m;
    }

    private String today() {
        return java.time.LocalDate.now().toString();
    }

    private String tomorrow() {
        return java.time.LocalDate.now().plusDays(1).toString();
    }

    @Test
    void createDraftDoesNotTouchStockAndGeneratesOrderNo() throws Exception {
        String token = admin();
        seed(token);
        Map<String, Object> body = orderBody(supplier, warehouse, today(),
                productA + ",10,10", productB + ",5,20.5");
        // 客户端伪造总金额应被忽略
        body.put("totalAmount", 1);
        JsonNode idNode = postOk(token, "/api/purchase/orders", body);
        long id = idNode.asLong();

        JsonNode detail = json(mockMvc.perform(authGet("/api/purchase/orders/" + id, token))
                .andExpect(status().isOk()).andReturn()).path("data");
        assertThat(detail.path("orderNo").asText()).matches("CG\\d{8}\\d{4}");
        assertThat(detail.path("status").asInt()).isZero();
        assertThat(detail.path("totalQty").decimalValue()).isEqualByComparingTo("15");
        assertThat(detail.path("totalAmount").decimalValue()).isEqualByComparingTo("202.50");
        assertThat(detail.path("items").size()).isEqualTo(2);
        // 草稿不动库存
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(flowCount(warehouse, productA)).isZero();
    }

    @Test
    void createValidationRejectsBadInput() throws Exception {
        String token = admin();
        seed(token);
        // 明细为空
        Map<String, Object> empty = orderBody(supplier, warehouse, today());
        MvcResult r1 = postRaw(token, "/api/purchase/orders", empty);
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        // qty <= 0
        MvcResult r2 = postRaw(token, "/api/purchase/orders", orderBody(supplier, warehouse, today(), productA + ",0,10"));
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        // 未来日期
        MvcResult r3 = postRaw(token, "/api/purchase/orders", orderBody(supplier, warehouse, tomorrow(), productA + ",1,10"));
        assertThat(r3.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r3).path("msg").asText()).contains("不能晚于今天");
        // 供应商不存在
        MvcResult r4 = postRaw(token, "/api/purchase/orders", orderBody(999999L, warehouse, today(), productA + ",1,10"));
        assertThat(r4.getResponse().getStatus()).isEqualTo(400);
        // 仓库不存在
        MvcResult r5 = postRaw(token, "/api/purchase/orders", orderBody(supplier, 999999L, today(), productA + ",1,10"));
        assertThat(r5.getResponse().getStatus()).isEqualTo(400);
        // 商品不存在
        MvcResult r6 = postRaw(token, "/api/purchase/orders", orderBody(supplier, warehouse, today(), 999999L + ",1,10"));
        assertThat(r6.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void auditIncreasesStockWithMovingAverageAndWritesFlow() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/purchase/orders",
                orderBody(supplier, warehouse, today(), productA + ",10,10", productB + ",5,20")).asLong();
        // 第一次入库：10 件 @ 10
        mockMvc.perform(post("/api/purchase/orders/" + id + "/audit").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("10");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("10.0000");
        Integer flows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE warehouse_id=? AND product_id=? "
                + "AND biz_type=? AND biz_id=? AND direction=1", Integer.class, warehouse, productA,
                BizType.PURCHASE_IN.getCode(), id);
        assertThat(flows).isEqualTo(1);

        JsonNode detail = json(mockMvc.perform(authGet("/api/purchase/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(1);
        assertThat(detail.path("auditBy").asLong()).isEqualTo(1L);
        assertThat(detail.path("auditTime").isMissingNode()).isFalse();
        assertThat(detail.path("auditTime").isNull()).isFalse();

        // 第二次入库：10 件 @ 12 → 均价 11
        long id2 = postOk(token, "/api/purchase/orders",
                orderBody(supplier, warehouse, today(), productA + ",10,12")).asLong();
        mockMvc.perform(post("/api/purchase/orders/" + id2 + "/audit").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("20");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("11.0000");
        // 流水 before/after 正确
        BigDecimal after = jdbcTemplate.queryForObject("SELECT after_qty FROM inv_flow WHERE biz_type=? AND biz_id=? "
                + "AND product_id=? ORDER BY id DESC LIMIT 1", BigDecimal.class, BizType.PURCHASE_IN.getCode(), id2, productA);
        assertThat(after).isEqualByComparingTo("20");
    }

    @Test
    void duplicateAuditRejectedAndEffectiveOrderCannotBeEditedOrDeleted() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/purchase/orders",
                orderBody(supplier, warehouse, today(), productA + ",10,10")).asLong();
        mockMvc.perform(post("/api/purchase/orders/" + id + "/audit").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        // 重复审核
        MvcResult dup = postRaw(token, "/api/purchase/orders/" + id + "/audit", "");
        assertThat(dup.getResponse().getStatus()).isIn(400, 409);
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("10");
        // 编辑已生效
        clearRepeat();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/purchase/orders/" + id)
                        .header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content(jsonOf(orderBody(supplier, warehouse, today(), productA + ",1,1"))))
                .andExpect(status().isBadRequest());
        // 删除已生效
        mockMvc.perform(delete("/api/purchase/orders/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void voidReversesStockAndWritesReverseFlow() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/purchase/orders",
                orderBody(supplier, warehouse, today(), productA + ",10,10")).asLong();
        mockMvc.perform(post("/api/purchase/orders/" + id + "/audit").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/purchase/orders/" + id + "/void").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo(BigDecimal.ZERO);
        // 反向流水：direction=-1 同 biz_type
        Integer rev = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND direction=-1 AND remark LIKE '%作废冲销%'", Integer.class, id, BizType.PURCHASE_IN.getCode());
        assertThat(rev).isEqualTo(1);
        JsonNode detail = json(mockMvc.perform(authGet("/api/purchase/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(2);
        // 再次作废 → 400
        MvcResult again = postRaw(token, "/api/purchase/orders/" + id + "/void", "");
        assertThat(again.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void voidRejectedWhenStockAlreadySoldOut() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/purchase/orders",
                orderBody(supplier, warehouse, today(), productA + ",10,10")).asLong();
        mockMvc.perform(post("/api/purchase/orders/" + id + "/audit").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        // 通过库存服务卖掉 6 件（测试事务内直接调用）
        stockService.stockOut(com.lighterp.module.inventory.service.StockService.out(warehouse, productA,
                new BigDecimal("6"), BizType.SALES_OUT, 0L, "XS-TEST", java.time.LocalDate.now(), "测试卖出"));
        MvcResult r = postRaw(token, "/api/purchase/orders/" + id + "/void", "");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r).path("msg").asText()).contains("库存不足");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("4");
        JsonNode detail = json(mockMvc.perform(authGet("/api/purchase/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(1);
    }

    @Test
    void paymentUpdatesPaidAmountAndRejectsOverpayAndVoid() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/purchase/orders",
                orderBody(supplier, warehouse, today(), productA + ",10,10")).asLong();
        // 草稿付款 → 400
        MvcResult draftPay = postRaw(token, "/api/purchase/orders/" + id + "/payments",
                Map.of("amount", 10, "method", 1));
        assertThat(draftPay.getResponse().getStatus()).isEqualTo(400);
        mockMvc.perform(post("/api/purchase/orders/" + id + "/audit").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        // 部分付款 60
        postOk(token, "/api/purchase/orders/" + id + "/payments",
                Map.of("amount", new BigDecimal("60"), "method", 2, "payDate", today(), "remark", "首付"));
        // 超额付款 → 400
        MvcResult over = postRaw(token, "/api/purchase/orders/" + id + "/payments",
                Map.of("amount", new BigDecimal("50"), "method", 1));
        assertThat(over.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(over).path("msg").asText()).contains("超过未付金额");
        JsonNode detail = json(mockMvc.perform(authGet("/api/purchase/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("paidAmount").decimalValue()).isEqualByComparingTo("60.00");
        assertThat(detail.path("payments").size()).isEqualTo(1);
        assertThat(detail.path("payments").get(0).path("type").asInt()).isEqualTo(2);
        assertThat(detail.path("payments").get(0).path("paymentNo").asText()).startsWith("FK");
        assertThat(detail.path("payments").get(0).path("partnerId").asLong()).isEqualTo(supplier);
        // 已付款后作废 → 400
        MvcResult voidR = postRaw(token, "/api/purchase/orders/" + id + "/void", "");
        assertThat(voidR.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(voidR).path("msg").asText()).contains("已付款");
        // 付款后清看板缓存
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x");
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x");
        postOk(token, "/api/purchase/orders/" + id + "/payments", Map.of("amount", new BigDecimal("40"), "method", 1));
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
    }

    @Test
    void deleteDraftOnlyAndDeletedDraftCannotBeAudited() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/purchase/orders",
                orderBody(supplier, warehouse, today(), productA + ",2,10")).asLong();
        mockMvc.perform(delete("/api/purchase/orders/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        // 逻辑删除后详情 404
        mockMvc.perform(authGet("/api/purchase/orders/" + id, token))
                .andExpect(status().isNotFound());
        // 审核已删除 → 404
        MvcResult audit = postRaw(token, "/api/purchase/orders/" + id + "/audit", "");
        assertThat(audit.getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void pageFiltersByStatusKeywordAndDate() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/purchase/orders",
                orderBody(supplier, warehouse, today(), productA + ",2,10")).asLong();
        mockMvc.perform(get("/api/purchase/orders").header("Authorization", bearer(token))
                        .param("status", "0").param("keyword", "测试").param("beginDate", today()).param("endDate", today()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
        JsonNode list = json(mockMvc.perform(get("/api/purchase/orders").header("Authorization", bearer(token))
                .param("status", "1").param("keyword", "不存在的单号")).andReturn()).path("data");
        assertThat(list.path("total").asInt()).isZero();
    }

    @Test
    void permissionsForPurchaseModule() throws Exception {
        String token = admin();
        seed(token);
        long whId = warehouse;
        String purchaser = login("purchaser", "123456");
        String sales = login("sales", "123456");
        String warehouseTok = login("warehouse", "123456");
        // SALES 创建采购单 → 403
        MvcResult r = postRaw(sales, "/api/purchase/orders", orderBody(supplier, whId, today(), productA + ",1,10"));
        assertThat(r.getResponse().getStatus()).isEqualTo(403);
        // PURCHASER 创建并审核 OK
        long id = postOk(purchaser, "/api/purchase/orders",
                orderBody(supplier, whId, today(), productA + ",1,10")).asLong();
        mockMvc.perform(post("/api/purchase/orders/" + id + "/audit").header("Authorization", bearer(purchaser)))
                .andExpect(status().isOk());
        // WAREHOUSE 审核采购单 → 403（无 purchase:order:audit）
        clearRepeat();
        mockMvc.perform(post("/api/purchase/orders/" + id + "/audit").header("Authorization", bearer(warehouseTok)))
                .andExpect(status().isForbidden());
        // WAREHOUSE 列表 → 200
        mockMvc.perform(get("/api/purchase/orders").header("Authorization", bearer(warehouseTok)))
                .andExpect(status().isOk());
        // SALES 列表 → 403（无 purchase:order:list）
        mockMvc.perform(get("/api/purchase/orders").header("Authorization", bearer(sales)))
                .andExpect(status().isForbidden());
        // 无 token → 401
        MvcResult noAuth = postNoAuth("/api/purchase/orders",
                orderBody(supplier, whId, today(), productA + ",1,10"));
        assertThat(noAuth.getResponse().getStatus()).isEqualTo(401);
    }
}
