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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 库存调拨单集成测试：审核（调出仓减、调入仓加、成本传递、流水 5/6）、调出不足整单回滚、作废反向、调入仓不足拒绝作废、校验与权限。
 */
@Transactional
class TransferIT extends ErpBaseIT {

    @Autowired
    private TransactionTemplate txTemplate;

    private long fromWh;
    private long toWh;
    private long productA;
    private long productB;
    private long customer;

    private void seed(String token) throws Exception {
        fromWh = createWarehouse(token, uniq("TFWH-A"), "调出测试仓");
        toWh = createWarehouse(token, uniq("TFWH-B"), "调入测试仓");
        customer = createCustomer(token, uniq("TFCUS"), "调拨测试客户");
        productA = createProduct(token, uniq("TFSKU-A"), "调拨测试商品A", "10", "15", "0", "0");
        productB = createProduct(token, uniq("TFSKU-B"), "调拨测试商品B", "20", "30", "0", "0");
        stockIn(fromWh, productA, "10", "10"); // 均价 10
        stockIn(fromWh, productB, "10", "20"); // 均价 20
    }

    private Map<String, Object> item(long productId, String qty) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal(qty));
        return it;
    }

    private Map<String, Object> transferBody(long from, long to, List<Map<String, Object>> items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fromWarehouseId", from);
        m.put("toWarehouseId", to);
        m.put("remark", "测试调拨单");
        m.put("items", items);
        return m;
    }

    private void sellFromToWh(String token, String qty) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerId", customer);
        m.put("warehouseId", toWh);
        m.put("orderDate", java.time.LocalDate.now().toString());
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productA);
        it.put("qty", new BigDecimal(qty));
        it.put("price", new BigDecimal("15"));
        m.put("items", List.of(it));
        long id = postOk(token, "/api/sales/orders", m).asLong();
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
    }

    @Test
    void auditMovesStockWithCostPassThroughAndVoidReverses() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "4")))).asLong();
        JsonNode draft = getOk(token, "/api/inventory/transfers/" + id);
        assertThat(draft.path("transferNo").asText()).matches("DB\\d{8}\\d{4}");
        assertThat(draft.path("status").asInt()).isZero();
        assertThat(draft.path("fromWarehouseName").asText()).isEqualTo("调出测试仓");
        assertThat(draft.path("toWarehouseName").asText()).isEqualTo("调入测试仓");
        assertThat(draft.path("items").size()).isEqualTo(1);
        assertThat(stockQty(fromWh, productA)).isEqualByComparingTo("10");
        assertThat(stockQty(toWh, productA)).isEqualByComparingTo("0");

        postOk(token, "/api/inventory/transfers/" + id + "/audit", "");
        assertThat(stockQty(fromWh, productA)).isEqualByComparingTo("6");
        assertThat(stockAvg(fromWh, productA)).isEqualByComparingTo("10.0000");
        assertThat(stockQty(toWh, productA)).isEqualByComparingTo("4");
        assertThat(stockAvg(toWh, productA)).isEqualByComparingTo("10.0000");
        // 明细回填 cost_price；流水 5（调拨出库 direction −1）与 6（调拨入库 direction 1）
        JsonNode after = getOk(token, "/api/inventory/transfers/" + id);
        assertThat(after.path("status").asInt()).isEqualTo(1);
        assertThat(after.path("statusName").asText()).isEqualTo("已生效");
        assertThat(after.path("items").get(0).path("costPrice").decimalValue()).isEqualByComparingTo("10.0000");
        Map<String, Object> outFlow = jdbcTemplate.queryForMap("SELECT quantity, price, amount, direction FROM inv_flow "
                + "WHERE biz_id=? AND biz_type=? AND warehouse_id=?", id, BizType.TRANSFER_OUT.getCode(), fromWh);
        assertThat((BigDecimal) outFlow.get("quantity")).isEqualByComparingTo("4");
        assertThat((BigDecimal) outFlow.get("price")).isEqualByComparingTo("10.0000");
        assertThat((BigDecimal) outFlow.get("amount")).isEqualByComparingTo("40.00");
        assertThat(((Number) outFlow.get("direction")).intValue()).isEqualTo(-1);
        Map<String, Object> inFlow = jdbcTemplate.queryForMap("SELECT quantity, price, amount, direction FROM inv_flow "
                + "WHERE biz_id=? AND biz_type=? AND warehouse_id=?", id, BizType.TRANSFER_IN.getCode(), toWh);
        assertThat((BigDecimal) inFlow.get("quantity")).isEqualByComparingTo("4");
        assertThat((BigDecimal) inFlow.get("price")).isEqualByComparingTo("10.0000");
        assertThat((BigDecimal) inFlow.get("amount")).isEqualByComparingTo("40.00");
        assertThat(((Number) inFlow.get("direction")).intValue()).isEqualTo(1);

        // 期间调出仓成本变化不影响作废：调出仓再入库 6 件 @ 20 → 均价 (6*10+120)/12 = 15
        stockIn(fromWh, productA, "6", "20");
        assertThat(stockAvg(fromWh, productA)).isEqualByComparingTo("15.0000");
        // 作废：调入仓按原成本 10 出库；调出仓按原成本 10 入库 → (12*15 + 40)/16 = 13.75
        postOk(token, "/api/inventory/transfers/" + id + "/void", "");
        assertThat(stockQty(toWh, productA)).isEqualByComparingTo("0");
        assertThat(stockQty(fromWh, productA)).isEqualByComparingTo("16");
        assertThat(stockAvg(fromWh, productA)).isEqualByComparingTo("13.7500");
        Integer revOut = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND warehouse_id=? AND direction=-1 AND remark LIKE '%作废冲销%'", Integer.class, id,
                BizType.TRANSFER_IN.getCode(), toWh);
        Integer revIn = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND warehouse_id=? AND direction=1 AND remark LIKE '%作废冲销%'", Integer.class, id,
                BizType.TRANSFER_OUT.getCode(), fromWh);
        assertThat(revOut).isEqualTo(1);
        assertThat(revIn).isEqualTo(1);
        // 作废入库成本取原 cost_price 10
        BigDecimal revInPrice = jdbcTemplate.queryForObject("SELECT price FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND warehouse_id=? AND direction=1 AND remark LIKE '%作废冲销%'", BigDecimal.class, id,
                BizType.TRANSFER_OUT.getCode(), fromWh);
        assertThat(revInPrice).isEqualByComparingTo("10.0000");
        assertThat(getOk(token, "/api/inventory/transfers/" + id).path("status").asInt()).isEqualTo(2);
        // 再次作废 → 400
        MvcResult again = postRaw(token, "/api/inventory/transfers/" + id + "/void", "");
        assertThat(again.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void insufficientSourceStockRollsBackWholeTransfer() throws Exception {
        String token = admin();
        long from = 0;
        long to = 0;
        long a = 0;
        long b = 0;
        long cus = 0;
        try {
            from = createWarehouse(token, uniq("TFRWH-A"), "回滚调出仓");
            to = createWarehouse(token, uniq("TFRWH-B"), "回滚调入仓");
            cus = createCustomer(token, uniq("TFRCUS"), "回滚调拨客户");
            a = createProduct(token, uniq("TFRSKU-A"), "回滚调拨商品A", "10", "15", "0", "0");
            b = createProduct(token, uniq("TFRSKU-B"), "回滚调拨商品B", "20", "30", "0", "0");
            final long ff = from;
            final long fa = a;
            final long fb = b;
            txTemplate.executeWithoutResult(s -> {
                stockIn(ff, fa, "10", "10");
                stockIn(ff, fb, "10", "20");
            });
            // 明细 A 3（足够）+ B 11（不足）→ 审核 400 且整单回滚
            List<Map<String, Object>> items = new ArrayList<>();
            items.add(item(fa, "3"));
            items.add(item(fb, "11"));
            long id = postOk(token, "/api/inventory/transfers", transferBody(ff, to, items)).asLong();
            MvcResult r = postRaw(token, "/api/inventory/transfers/" + id + "/audit", "");
            assertThat(r.getResponse().getStatus()).isEqualTo(400);
            String msg = json(r).path("msg").asText();
            assertThat(msg).contains("回滚调拨商品B").contains("当前 10").contains("需要 11");
            // 调出仓 A 仍为 10（3 件被回滚），调入仓无库存；无调拨流水；状态仍草稿
            assertThat(stockQty(from, a)).isEqualByComparingTo("10");
            assertThat(stockQty(to, a)).isEqualByComparingTo("0");
            assertThat(stockQty(from, b)).isEqualByComparingTo("10");
            Integer tfFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type IN (5,6)",
                    Integer.class, id);
            assertThat(tfFlows).isZero();
            Integer status = jdbcTemplate.queryForObject("SELECT status FROM inv_transfer WHERE id=?", Integer.class, id);
            assertThat(status).isZero();
        } finally {
            cleanupErpData(from > 0 ? from : null, List.of(a, b), cus > 0 ? cus : null, null);
            if (to > 0) {
                cleanupErpData(to, null, null, null);
            }
        }
    }

    @Test
    void voidRejectedWhenDestinationStockAlreadySoldOut() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "4")))).asLong();
        postOk(token, "/api/inventory/transfers/" + id + "/audit", "");
        // 调入仓 4 件卖出 1 件 → 剩 3 件
        sellFromToWh(token, "1");
        assertThat(stockQty(toWh, productA)).isEqualByComparingTo("3");
        // 作废需从调入仓出库 4 件 → 库存不足 400，状态仍为已生效，库存不变
        MvcResult r = postRaw(token, "/api/inventory/transfers/" + id + "/void", "");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r).path("msg").asText()).contains("库存不足");
        assertThat(stockQty(toWh, productA)).isEqualByComparingTo("3");
        assertThat(stockQty(fromWh, productA)).isEqualByComparingTo("6");
        mockMvc.perform(authGet("/api/inventory/transfers/" + id, token))
                .andExpect(jsonPath("$.data.status").value(1));
    }

    @Test
    void validationAndDraftLifecycle() throws Exception {
        String token = admin();
        seed(token);
        // 调出 = 调入 → 400
        MvcResult same = postRaw(token, "/api/inventory/transfers",
                transferBody(fromWh, fromWh, List.of(item(productA, "1"))));
        assertThat(same.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(same).path("msg").asText()).contains("不能相同");
        // 仓库不存在 → 400
        MvcResult noWh = postRaw(token, "/api/inventory/transfers",
                transferBody(fromWh, 999999L, List.of(item(productA, "1"))));
        assertThat(noWh.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(noWh).path("msg").asText()).contains("调入仓库不存在");
        // 数量 ≤ 0 → 400（Bean Validation）
        MvcResult zeroQty = postRaw(token, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "0"))));
        assertThat(zeroQty.getResponse().getStatus()).isEqualTo(400);
        // 同商品重复行 → 400
        MvcResult dup = postRaw(token, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "1"), item(productA, "2"))));
        assertThat(dup.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(dup).path("msg").asText()).contains("重复");
        // 明细为空 → 400
        MvcResult empty = postRaw(token, "/api/inventory/transfers", transferBody(fromWh, toWh, List.of()));
        assertThat(empty.getResponse().getStatus()).isEqualTo(400);
        // 商品不存在 → 400
        MvcResult noProd = postRaw(token, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(999999L, "1"))));
        assertThat(noProd.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(noProd).path("msg").asText()).contains("商品不存在");

        // 草稿：修改、列表筛选、草稿不可作废、删除
        long id = postOk(token, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "1")))).asLong();
        putOk(token, "/api/inventory/transfers/" + id,
                transferBody(fromWh, toWh, List.of(item(productA, "2"), item(productB, "1"))));
        JsonNode detail = getOk(token, "/api/inventory/transfers/" + id);
        assertThat(detail.path("items").size()).isEqualTo(2);
        assertThat(detail.path("items").get(0).path("qty").decimalValue()).isEqualByComparingTo("2");
        mockMvc.perform(authGet("/api/inventory/transfers?warehouseId=" + fromWh + "&status=0", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
        MvcResult draftVoid = postRaw(token, "/api/inventory/transfers/" + id + "/void", "");
        assertThat(draftVoid.getResponse().getStatus()).isEqualTo(400);
        deleteOk(token, "/api/inventory/transfers/" + id);
        mockMvc.perform(authGet("/api/inventory/transfers/" + id, token)).andExpect(status().isNotFound());

        // 已生效：不可改、不可删、不可重复审核
        long id2 = postOk(token, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productB, "1")))).asLong();
        postOk(token, "/api/inventory/transfers/" + id2 + "/audit", "");
        MvcResult upd = putRaw(token, "/api/inventory/transfers/" + id2,
                transferBody(fromWh, toWh, List.of(item(productB, "2"))));
        assertThat(upd.getResponse().getStatus()).isEqualTo(400);
        MvcResult del = mockMvc.perform(authDelete("/api/inventory/transfers/" + id2, token)).andReturn();
        assertThat(del.getResponse().getStatus()).isEqualTo(400);
        MvcResult reAudit = postRaw(token, "/api/inventory/transfers/" + id2 + "/audit", "");
        assertThat(reAudit.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void permissions() throws Exception {
        String token = admin();
        seed(token);
        String sales = login("sales", "123456");
        String warehouseTok = login("warehouse", "123456");
        String boss = login("boss", "123456");
        // SALES → 403
        mockMvc.perform(get("/api/inventory/transfers").header("Authorization", bearer(sales)))
                .andExpect(status().isForbidden());
        MvcResult r = postRaw(sales, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "1"))));
        assertThat(r.getResponse().getStatus()).isEqualTo(403);
        // WAREHOUSE → 200（建、审、作废）
        mockMvc.perform(get("/api/inventory/transfers").header("Authorization", bearer(warehouseTok)))
                .andExpect(status().isOk());
        long id = postOk(warehouseTok, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "1")))).asLong();
        postOk(warehouseTok, "/api/inventory/transfers/" + id + "/audit", "");
        postOk(warehouseTok, "/api/inventory/transfers/" + id + "/void", "");
        // BOSS 只读
        mockMvc.perform(get("/api/inventory/transfers").header("Authorization", bearer(boss)))
                .andExpect(status().isOk());
        MvcResult rb = postRaw(boss, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "1"))));
        assertThat(rb.getResponse().getStatus()).isEqualTo(403);
        // 未登录 → 401
        mockMvc.perform(get("/api/inventory/transfers")).andExpect(status().isUnauthorized());
    }

    @Test
    void auditAndVoidEvictReportCache() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/inventory/transfers",
                transferBody(fromWh, toWh, List.of(item(productA, "2")))).asLong();
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/inventory/transfers/" + id + "/audit", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/inventory/transfers/" + id + "/void", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
    }

}
