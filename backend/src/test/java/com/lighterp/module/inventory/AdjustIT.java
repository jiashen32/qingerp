package com.lighterp.module.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.enums.BizType;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 库存调整单集成测试：正负明细审核（流水 9/10）、自动价与指定价、作废反向、负数库存不足回滚、校验与权限。
 */
@Transactional
class AdjustIT extends ErpBaseIT {

    @Autowired
    private TransactionTemplate txTemplate;

    private long warehouse;
    private long productA;
    private long productB;
    private long productC;

    private void seed(String token) throws Exception {
        warehouse = createWarehouse(token, uniq("ADWH"), "调整测试仓");
        productA = createProduct(token, uniq("ADSKU-A"), "调整测试商品A", "10", "15", "0", "0");
        productB = createProduct(token, uniq("ADSKU-B"), "调整测试商品B", "20", "30", "0", "0");
        productC = createProduct(token, uniq("ADSKU-C"), "调整测试商品C", "7", "10", "0", "0");
        stockIn(warehouse, productA, "10", "10"); // 均价 10
        stockIn(warehouse, productB, "20", "12"); // 均价 12
    }

    private Map<String, Object> item(long productId, String qty, String price) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal(qty));
        if (price != null) {
            it.put("price", new BigDecimal(price));
        }
        return it;
    }

    private Map<String, Object> adjustBody(long wh, Integer type, List<Map<String, Object>> items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("warehouseId", wh);
        m.put("adjustType", type);
        m.put("reason", "测试调整原因");
        m.put("remark", "测试调整单");
        m.put("items", items);
        return m;
    }

    private BigDecimal flowSum(long bizId, int bizType, int direction) {
        BigDecimal v = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(quantity),0) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND direction=?", BigDecimal.class, bizId, bizType, direction);
        return v == null ? BigDecimal.ZERO : v;
    }

    @Test
    void mixedLinesAuditUpdatesStockAndFlowsThenVoidReverses() throws Exception {
        String token = admin();
        seed(token);
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(item(productA, "5", "8"));
        items.add(item(productB, "-4", null));
        long id = postOk(token, "/api/inventory/adjusts", adjustBody(warehouse, 1, items)).asLong();

        // 创建草稿：不改变库存；单号 TZ 开头；明细金额为空
        JsonNode draft = getOk(token, "/api/inventory/adjusts/" + id);
        assertThat(draft.path("adjustNo").asText()).matches("TZ\\d{8}\\d{4}");
        assertThat(draft.path("status").asInt()).isZero();
        assertThat(draft.path("statusName").asText()).isEqualTo("草稿");
        assertThat(draft.path("adjustTypeName").asText()).isEqualTo("盘盈");
        assertThat(draft.path("warehouseName").asText()).isEqualTo("调整测试仓");
        assertThat(draft.path("items").size()).isEqualTo(2);
        assertThat(draft.path("items").get(0).path("qty").decimalValue()).isEqualByComparingTo("5");
        assertThat(draft.path("items").get(0).path("price").decimalValue()).isEqualByComparingTo("8.0000");
        assertThat(draft.path("items").get(0).path("amount").isNull()).isTrue();
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("10");
        assertThat(stockQty(warehouse, productB)).isEqualByComparingTo("20");

        // 审核：A +5@8 → 15 件均价 (10*10+40)/15 = 9.3333；B −4@均价12 → 16 件均价 12
        mockMvc.perform(post("/api/inventory/adjusts/" + id + "/audit").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("15");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("9.3333");
        assertThat(stockQty(warehouse, productB)).isEqualByComparingTo("16");
        assertThat(stockAvg(warehouse, productB)).isEqualByComparingTo("12.0000");
        // 流水：biz_type 9 调整增 direction=1；biz_type 10 调整减 direction=-1
        Map<String, Object> fA = jdbcTemplate.queryForMap("SELECT quantity, price, amount, before_qty, after_qty, direction, biz_no "
                + "FROM inv_flow WHERE biz_id=? AND biz_type=? AND product_id=?", id, BizType.ADJUST_GAIN.getCode(), productA);
        assertThat((BigDecimal) fA.get("quantity")).isEqualByComparingTo("5");
        assertThat((BigDecimal) fA.get("price")).isEqualByComparingTo("8.0000");
        assertThat((BigDecimal) fA.get("amount")).isEqualByComparingTo("40.00");
        assertThat((BigDecimal) fA.get("before_qty")).isEqualByComparingTo("10");
        assertThat((BigDecimal) fA.get("after_qty")).isEqualByComparingTo("15");
        assertThat(((Number) fA.get("direction")).intValue()).isEqualTo(1);
        Map<String, Object> fB = jdbcTemplate.queryForMap("SELECT quantity, price, amount, before_qty, after_qty, direction "
                + "FROM inv_flow WHERE biz_id=? AND biz_type=? AND product_id=?", id, BizType.ADJUST_LOSS.getCode(), productB);
        assertThat((BigDecimal) fB.get("quantity")).isEqualByComparingTo("4");
        assertThat((BigDecimal) fB.get("price")).isEqualByComparingTo("12.0000");
        assertThat((BigDecimal) fB.get("amount")).isEqualByComparingTo("48.00");
        assertThat((BigDecimal) fB.get("before_qty")).isEqualByComparingTo("20");
        assertThat((BigDecimal) fB.get("after_qty")).isEqualByComparingTo("16");
        assertThat(((Number) fB.get("direction")).intValue()).isEqualTo(-1);
        // 明细回填：A price=8 amount=40；B price=12 amount=-48
        JsonNode afterAudit = getOk(token, "/api/inventory/adjusts/" + id);
        assertThat(afterAudit.path("status").asInt()).isEqualTo(1);
        assertThat(afterAudit.path("auditTime").isNull()).isFalse();
        assertThat(afterAudit.path("items").get(0).path("price").decimalValue()).isEqualByComparingTo("8.0000");
        assertThat(afterAudit.path("items").get(0).path("amount").decimalValue()).isEqualByComparingTo("40.00");
        assertThat(afterAudit.path("items").get(1).path("price").decimalValue()).isEqualByComparingTo("12.0000");
        assertThat(afterAudit.path("items").get(1).path("amount").decimalValue()).isEqualByComparingTo("-48.00");

        // 作废：正向调整作废按当前均价出库（A 5 件 @ 9.3333 → 46.67）；负向调整作废按 item.price 回补（B 4 @ 12）
        postOk(token, "/api/inventory/adjusts/" + id + "/void", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("10");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("9.3333");
        assertThat(stockQty(warehouse, productB)).isEqualByComparingTo("20");
        assertThat(stockAvg(warehouse, productB)).isEqualByComparingTo("12.0000");
        // 反向流水备注含「作废冲销」
        Integer revA = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND direction=-1 AND remark LIKE '%作废冲销%'", Integer.class, id, BizType.ADJUST_GAIN.getCode());
        Integer revB = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND direction=1 AND remark LIKE '%作废冲销%'", Integer.class, id, BizType.ADJUST_LOSS.getCode());
        assertThat(revA).isEqualTo(1);
        assertThat(revB).isEqualTo(1);
        BigDecimal revPrice = jdbcTemplate.queryForObject("SELECT price FROM inv_flow WHERE biz_id=? AND biz_type=? AND direction=-1",
                BigDecimal.class, id, BizType.ADJUST_GAIN.getCode());
        assertThat(revPrice).isEqualByComparingTo("9.3333");
        JsonNode afterVoid = getOk(token, "/api/inventory/adjusts/" + id);
        assertThat(afterVoid.path("status").asInt()).isEqualTo(2);
        // 再次作废 → 400
        MvcResult again = postRaw(token, "/api/inventory/adjusts/" + id + "/void", "");
        assertThat(again.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(again).path("msg").asText()).contains("仅已生效");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void negativeLineInsufficientStockRejectsAndRollsBackWholeAdjust() throws Exception {
        String token = admin();
        long wh = 0;
        long a = 0;
        long b = 0;
        try {
            wh = createWarehouse(token, uniq("NEGWH"), "负数回滚仓");
            a = createProduct(token, uniq("NEGSKU-A"), "负数回滚商品A", "10", "15", "0", "0");
            b = createProduct(token, uniq("NEGSKU-B"), "负数回滚商品B", "20", "30", "0", "0");
            final long fw = wh;
            final long fa = a;
            final long fb = b;
            // 初始库存：A 10、B 20（独立事务提交）
            txTemplate.executeWithoutResult(s -> {
                stockIn(fw, fa, "10", "10");
                stockIn(fw, fb, "20", "12");
            });
            // 明细 A +2（可成功）+ B −25（超过 B 库存 20）→ 审核 400 且整单回滚
            List<Map<String, Object>> items = new ArrayList<>();
            items.add(item(fa, "2", null));
            items.add(item(fb, "-25", null));
            long id = postOk(token, "/api/inventory/adjusts", adjustBody(fw, 2, items)).asLong();
            MvcResult r = postRaw(token, "/api/inventory/adjusts/" + id + "/audit", "");
            assertThat(r.getResponse().getStatus()).isEqualTo(400);
            String msg = json(r).path("msg").asText();
            assertThat(msg).contains("负数回滚商品B").contains("当前 20").contains("需要 25");
            // 整单回滚：A 仍为 10（+2 被回滚）、B 仍为 20；无调整流水；单据仍为草稿
            assertThat(stockQty(wh, a)).isEqualByComparingTo("10");
            assertThat(stockQty(wh, b)).isEqualByComparingTo("20");
            Integer adjFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type IN (9,10)",
                    Integer.class, id);
            assertThat(adjFlows).isZero();
            Integer status = jdbcTemplate.queryForObject("SELECT status FROM inv_adjust WHERE id=?", Integer.class, id);
            assertThat(status).isZero();
        } finally {
            cleanupErpData(wh > 0 ? wh : null, List.of(a, b), null, null);
        }
    }

    @Test
    void validationAndDraftLifecycle() throws Exception {
        String token = admin();
        seed(token);
        // 明细全零 → 400
        MvcResult zero = postRaw(token, "/api/inventory/adjusts",
                adjustBody(warehouse, 1, List.of(item(productA, "0", null))));
        assertThat(zero.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(zero).path("msg").asText()).contains("非零");
        // 同商品重复行 → 400
        MvcResult dup = postRaw(token, "/api/inventory/adjusts",
                adjustBody(warehouse, 1, List.of(item(productA, "1", null), item(productA, "2", null))));
        assertThat(dup.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(dup).path("msg").asText()).contains("重复");
        // 调整类型无效 → 400
        MvcResult badType = postRaw(token, "/api/inventory/adjusts",
                adjustBody(warehouse, 6, List.of(item(productA, "1", null))));
        assertThat(badType.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(badType).path("msg").asText()).contains("调整类型无效");
        // 明细为空 → 400
        MvcResult empty = postRaw(token, "/api/inventory/adjusts", adjustBody(warehouse, 1, List.of()));
        assertThat(empty.getResponse().getStatus()).isEqualTo(400);
        // 仓库/商品不存在 → 400
        MvcResult noWh = postRaw(token, "/api/inventory/adjusts", adjustBody(999999L, 1, List.of(item(productA, "1", null))));
        assertThat(noWh.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(noWh).path("msg").asText()).contains("仓库不存在");
        MvcResult noProd = postRaw(token, "/api/inventory/adjusts", adjustBody(warehouse, 1, List.of(item(999999L, "1", null))));
        assertThat(noProd.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(noProd).path("msg").asText()).contains("商品不存在");

        // 草稿：修改、删除
        long id = postOk(token, "/api/inventory/adjusts", adjustBody(warehouse, 2, List.of(item(productA, "-1", null)))).asLong();
        putOk(token, "/api/inventory/adjusts/" + id, adjustBody(warehouse, 2, List.of(item(productA, "-2", null))));
        JsonNode detail = getOk(token, "/api/inventory/adjusts/" + id);
        assertThat(detail.path("items").get(0).path("qty").decimalValue()).isEqualByComparingTo("-2");
        assertThat(detail.path("adjustTypeName").asText()).isEqualTo("盘亏");
        // 草稿不可作废
        MvcResult draftVoid = postRaw(token, "/api/inventory/adjusts/" + id + "/void", "");
        assertThat(draftVoid.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(draftVoid).path("msg").asText()).contains("仅已生效");
        // 删除草稿 → 详情 404
        deleteOk(token, "/api/inventory/adjusts/" + id);
        mockMvc.perform(authGet("/api/inventory/adjusts/" + id, token)).andExpect(status().isNotFound());

        // 已生效：不可改、不可删、不可重复审核
        long id2 = postOk(token, "/api/inventory/adjusts", adjustBody(warehouse, 2, List.of(item(productB, "-1", null)))).asLong();
        postOk(token, "/api/inventory/adjusts/" + id2 + "/audit", "");
        MvcResult upd = putRaw(token, "/api/inventory/adjusts/" + id2, adjustBody(warehouse, 2, List.of(item(productB, "-2", null))));
        assertThat(upd.getResponse().getStatus()).isEqualTo(400);
        MvcResult del = mockMvc.perform(authDelete("/api/inventory/adjusts/" + id2, token)).andReturn();
        assertThat(del.getResponse().getStatus()).isEqualTo(400);
        MvcResult reAudit = postRaw(token, "/api/inventory/adjusts/" + id2 + "/audit", "");
        assertThat(reAudit.getResponse().getStatus()).isEqualTo(400);

        // 列表筛选
        mockMvc.perform(authGet("/api/inventory/adjusts?warehouseId=" + warehouse + "&status=1", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].warehouseName").value("调整测试仓"));
    }

    @Test
    void autoPriceWhenPriceNullAndGivenPriceKept() throws Exception {
        String token = admin();
        seed(token);
        // A 当前均价 10，正数行 price 空 → 自动价 10
        long idA = postOk(token, "/api/inventory/adjusts",
                adjustBody(warehouse, 4, List.of(item(productA, "3", null)))).asLong();
        postOk(token, "/api/inventory/adjusts/" + idA + "/audit", "");
        JsonNode a = getOk(token, "/api/inventory/adjusts/" + idA);
        assertThat(a.path("items").get(0).path("price").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(a.path("items").get(0).path("amount").decimalValue()).isEqualByComparingTo("30.00");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("13");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("10.0000");
        // C 无库存，正数行 price 空 → 取商品参考进价 7
        long idC = postOk(token, "/api/inventory/adjusts",
                adjustBody(warehouse, 1, List.of(item(productC, "2", null)))).asLong();
        postOk(token, "/api/inventory/adjusts/" + idC + "/audit", "");
        JsonNode c = getOk(token, "/api/inventory/adjusts/" + idC);
        assertThat(c.path("items").get(0).path("price").decimalValue()).isEqualByComparingTo("7.0000");
        assertThat(c.path("items").get(0).path("amount").decimalValue()).isEqualByComparingTo("14.00");
        assertThat(stockQty(warehouse, productC)).isEqualByComparingTo("2");
        assertThat(stockAvg(warehouse, productC)).isEqualByComparingTo("7.0000");
        // 审核后流水合计 = 变更数量
        assertThat(flowSum(idA, BizType.ADJUST_GAIN.getCode(), 1)).isEqualByComparingTo("3");
        assertThat(flowSum(idC, BizType.ADJUST_GAIN.getCode(), 1)).isEqualByComparingTo("2");
    }

    @Test
    void permissions() throws Exception {
        String token = admin();
        seed(token);
        String sales = login("sales", "123456");
        String warehouseTok = login("warehouse", "123456");
        String boss = login("boss", "123456");
        // SALES 无权访问调整单 → 403
        mockMvc.perform(get("/api/inventory/adjusts").header("Authorization", bearer(sales)))
                .andExpect(status().isForbidden());
        MvcResult r1 = postRaw(sales, "/api/inventory/adjusts",
                adjustBody(warehouse, 1, List.of(item(productA, "1", null))));
        assertThat(r1.getResponse().getStatus()).isEqualTo(403);
        // WAREHOUSE 可查、可建、可审核 → 200
        mockMvc.perform(get("/api/inventory/adjusts").header("Authorization", bearer(warehouseTok)))
                .andExpect(status().isOk());
        long id = postOk(warehouseTok, "/api/inventory/adjusts", adjustBody(warehouse, 1, List.of(item(productA, "1", null)))).asLong();
        postOk(warehouseTok, "/api/inventory/adjusts/" + id + "/audit", "");
        // BOSS 只读：列表 200，新增 403
        mockMvc.perform(get("/api/inventory/adjusts").header("Authorization", bearer(boss)))
                .andExpect(status().isOk());
        MvcResult r2 = postRaw(boss, "/api/inventory/adjusts", adjustBody(warehouse, 1, List.of(item(productA, "1", null))));
        assertThat(r2.getResponse().getStatus()).isEqualTo(403);
        // 未登录 → 401
        mockMvc.perform(get("/api/inventory/adjusts")).andExpect(status().isUnauthorized());
    }

    @Test
    void auditAndVoidEvictReportCache() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/inventory/adjusts",
                adjustBody(warehouse, 1, List.of(item(productA, "2", null)))).asLong();
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/inventory/adjusts/" + id + "/audit", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/inventory/adjusts/" + id + "/void", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
    }

}
