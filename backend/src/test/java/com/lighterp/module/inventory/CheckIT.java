package com.lighterp.module.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.enums.BizType;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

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
 * 库存盘点单集成测试：快照、唯一草稿、录入实盘、审核按实时库存重算差异、空实盘跳过、不可作废/编辑、删除重开、权限。
 */
@Transactional
class CheckIT extends ErpBaseIT {

    private long warehouse;
    private long productA;
    private long productB;
    private long customer;

    private void seed(String token) throws Exception {
        warehouse = createWarehouse(token, uniq("CKWH"), "盘点测试仓");
        customer = createCustomer(token, uniq("CKCUS"), "盘点测试客户");
        productA = createProduct(token, uniq("CKSKU-A"), "盘点测试商品A", "10", "15", "0", "0");
        productB = createProduct(token, uniq("CKSKU-B"), "盘点测试商品B", "12", "20", "0", "0");
        stockIn(warehouse, productA, "10", "10"); // 均价 10
        stockIn(warehouse, productB, "20", "12"); // 均价 12
    }

    private Map<String, Object> createBody(long wh) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("warehouseId", wh);
        m.put("remark", "盘点测试");
        return m;
    }

    private void sell(String token, long wh, long productId, String qty) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerId", customer);
        m.put("warehouseId", wh);
        m.put("orderDate", java.time.LocalDate.now().toString());
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal(qty));
        it.put("price", new BigDecimal("15"));
        m.put("items", List.of(it));
        long id = postOk(token, "/api/sales/orders", m).asLong();
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
    }

    private Map<String, Object> saveItem(long itemId, String actualQty) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("id", itemId);
        it.put("actualQty", actualQty == null ? null : new BigDecimal(actualQty));
        return it;
    }

    private JsonNode itemOf(JsonNode detail, long productId) {
        for (JsonNode it : detail.path("items")) {
            if (it.path("productId").asLong() == productId) {
                return it;
            }
        }
        throw new AssertionError("明细中未找到商品 " + productId);
    }

    @Test
    void snapshotUniqueDraftRecalcOnAuditAndTerminalStates() throws Exception {
        String token = admin();
        seed(token);
        // 创建盘点单：快照两个有库存商品，单号 PD 开头，状态草稿
        long id = postOk(token, "/api/inventory/checks", createBody(warehouse)).asLong();
        JsonNode detail = getOk(token, "/api/inventory/checks/" + id);
        assertThat(detail.path("checkNo").asText()).matches("PD\\d{8}\\d{4}");
        assertThat(detail.path("status").asInt()).isZero();
        assertThat(detail.path("statusName").asText()).isEqualTo("草稿");
        assertThat(detail.path("warehouseName").asText()).isEqualTo("盘点测试仓");
        assertThat(detail.path("items").size()).isEqualTo(2);
        JsonNode itA = itemOf(detail, productA);
        JsonNode itB = itemOf(detail, productB);
        assertThat(itA.path("bookQty").decimalValue()).isEqualByComparingTo("10");
        assertThat(itA.path("actualQty").isNull()).isTrue();
        assertThat(itA.path("diffQty").isNull()).isTrue();
        assertThat(itA.path("currentQty").decimalValue()).isEqualByComparingTo("10");
        assertThat(itB.path("bookQty").decimalValue()).isEqualByComparingTo("20");

        // 同仓库再次创建 → 400
        MvcResult dup = postRaw(token, "/api/inventory/checks", createBody(warehouse));
        assertThat(dup.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(dup).path("msg").asText()).contains("该仓库已有未完成的盘点单");
        // 列表含 itemCount
        mockMvc.perform(authGet("/api/inventory/checks?warehouseId=" + warehouse + "&status=0", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].itemCount").value(2))
                .andExpect(jsonPath("$.data.list[0].warehouseName").value("盘点测试仓"));

        // 快照后做一张销售单改变库存：A 卖 3 → 实时库存 7
        sell(token, warehouse, productA, "3");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("7");

        // 录入实盘：A 8（盘盈 +1），B 15（盘亏 −5）；同时校验非法入参
        MvcResult neg = putRaw(token, "/api/inventory/checks/" + id + "/items",
                Map.of("items", List.of(saveItem(itA.path("id").asLong(), "-1"))));
        assertThat(neg.getResponse().getStatus()).isEqualTo(400);
        MvcResult badItem = putRaw(token, "/api/inventory/checks/" + id + "/items",
                Map.of("items", List.of(saveItem(999999L, "1"))));
        assertThat(badItem.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(badItem).path("msg").asText()).contains("盘点明细不存在");
        // 只保存 A，审核前 B 仍为未盘 → 用另一草稿验证；此处先保存两行
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(saveItem(itA.path("id").asLong(), "8"));
        rows.add(saveItem(itB.path("id").asLong(), "15"));
        putOk(token, "/api/inventory/checks/" + id + "/items", Map.of("items", rows));

        // 审核：book_qty 按实时库存重算
        postOk(token, "/api/inventory/checks/" + id + "/audit", "");
        JsonNode after = getOk(token, "/api/inventory/checks/" + id);
        assertThat(after.path("status").asInt()).isEqualTo(1);
        assertThat(after.path("statusName").asText()).isEqualTo("已审核");
        assertThat(after.path("auditTime").isNull()).isFalse();
        JsonNode a2 = itemOf(after, productA);
        JsonNode b2 = itemOf(after, productB);
        assertThat(a2.path("bookQty").decimalValue()).isEqualByComparingTo("7");
        assertThat(a2.path("actualQty").decimalValue()).isEqualByComparingTo("8");
        assertThat(a2.path("diffQty").decimalValue()).isEqualByComparingTo("1");
        assertThat(a2.path("costPrice").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(b2.path("bookQty").decimalValue()).isEqualByComparingTo("20");
        assertThat(b2.path("actualQty").decimalValue()).isEqualByComparingTo("15");
        assertThat(b2.path("diffQty").decimalValue()).isEqualByComparingTo("-5");
        assertThat(b2.path("costPrice").decimalValue()).isEqualByComparingTo("12.0000");
        // 库存：A 7 + 1 = 8（均价 10 不变）；B 20 − 5 = 15（均价 12 不变）
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("8");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("10.0000");
        assertThat(stockQty(warehouse, productB)).isEqualByComparingTo("15");
        assertThat(stockAvg(warehouse, productB)).isEqualByComparingTo("12.0000");
        // 流水：盘盈 biz_type 7 direction=1 qty 1；盘亏 biz_type 8 direction=-1 qty 5
        Map<String, Object> gainFlow = jdbcTemplate.queryForMap("SELECT quantity, price, amount, direction, biz_no FROM inv_flow "
                + "WHERE biz_id=? AND biz_type=? AND product_id=?", id, BizType.CHECK_GAIN.getCode(), productA);
        assertThat((BigDecimal) gainFlow.get("quantity")).isEqualByComparingTo("1");
        assertThat((BigDecimal) gainFlow.get("price")).isEqualByComparingTo("10.0000");
        assertThat((BigDecimal) gainFlow.get("amount")).isEqualByComparingTo("10.00");
        assertThat(((Number) gainFlow.get("direction")).intValue()).isEqualTo(1);
        assertThat((String) gainFlow.get("biz_no")).startsWith("PD");
        Map<String, Object> lossFlow = jdbcTemplate.queryForMap("SELECT quantity, price, amount, direction FROM inv_flow "
                + "WHERE biz_id=? AND biz_type=? AND product_id=?", id, BizType.CHECK_LOSS.getCode(), productB);
        assertThat((BigDecimal) lossFlow.get("quantity")).isEqualByComparingTo("5");
        assertThat((BigDecimal) lossFlow.get("price")).isEqualByComparingTo("12.0000");
        assertThat((BigDecimal) lossFlow.get("amount")).isEqualByComparingTo("60.00");
        assertThat(((Number) lossFlow.get("direction")).intValue()).isEqualTo(-1);

        // 审核后：不可作废（400「盘点单不支持作废」）、不可编辑、不可删除
        MvcResult voidR = postRaw(token, "/api/inventory/checks/" + id + "/void", "");
        assertThat(voidR.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(voidR).path("msg").asText()).contains("盘点单不支持作废");
        MvcResult editR = putRaw(token, "/api/inventory/checks/" + id + "/items",
                Map.of("items", List.of(saveItem(itA.path("id").asLong(), "9"))));
        assertThat(editR.getResponse().getStatus()).isEqualTo(400);
        MvcResult delR = mockMvc.perform(authDelete("/api/inventory/checks/" + id, token)).andReturn();
        assertThat(delR.getResponse().getStatus()).isEqualTo(400);
        // 已审核后同仓库可重新创建
        long next = postOk(token, "/api/inventory/checks", createBody(warehouse)).asLong();
        assertThat(next).isGreaterThan(0);
    }

    @Test
    void emptyActualRowsSkippedAndAllEmptyRejected() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/inventory/checks", createBody(warehouse)).asLong();
        JsonNode detail = getOk(token, "/api/inventory/checks/" + id);
        long itemA = itemOf(detail, productA).path("id").asLong();
        // 全部未录 → 审核 400「请至少录入一行实盘数量」
        MvcResult r1 = postRaw(token, "/api/inventory/checks/" + id + "/audit", "");
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r1).path("msg").asText()).contains("请至少录入一行实盘数量");
        // 仅给 B 保存空实盘 → 仍全部为空 → 400
        putOk(token, "/api/inventory/checks/" + id + "/items", Map.of("items", List.of(saveItem(itemA, null))));
        MvcResult r2 = postRaw(token, "/api/inventory/checks/" + id + "/audit", "");
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r2).path("msg").asText()).contains("请至少录入一行实盘数量");

        // 只录 A=12（原账面 10 → 盘盈 2）；B 保持未盘（跳过）
        putOk(token, "/api/inventory/checks/" + id + "/items", Map.of("items", List.of(saveItem(itemA, "12"))));
        postOk(token, "/api/inventory/checks/" + id + "/audit", "");
        JsonNode after = getOk(token, "/api/inventory/checks/" + id);
        JsonNode a = itemOf(after, productA);
        JsonNode b = itemOf(after, productB);
        assertThat(a.path("diffQty").decimalValue()).isEqualByComparingTo("2");
        assertThat(a.path("costPrice").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(b.path("actualQty").isNull()).isTrue();
        assertThat(b.path("diffQty").decimalValue()).isEqualByComparingTo("0");
        assertThat(b.path("costPrice").isNull()).isTrue();
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("12");
        assertThat(stockQty(warehouse, productB)).isEqualByComparingTo("20");
        Integer bFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND product_id=? "
                + "AND biz_type IN (7,8)", Integer.class, id, productB);
        assertThat(bFlows).isZero();
        Integer aFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND product_id=? "
                + "AND biz_type IN (7,8)", Integer.class, id, productA);
        assertThat(aFlows).isEqualTo(1);
    }

    @Test
    void deleteDraftThenCanCreateAgain() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/inventory/checks", createBody(warehouse)).asLong();
        // 草稿不可审核为空 → 已在上个用例覆盖；草稿删除
        deleteOk(token, "/api/inventory/checks/" + id);
        mockMvc.perform(authGet("/api/inventory/checks/" + id, token)).andExpect(status().isNotFound());
        // 删除后可重新创建
        long again = postOk(token, "/api/inventory/checks", createBody(warehouse)).asLong();
        assertThat(again).isGreaterThan(0);
        // 无效仓库 → 400
        MvcResult noWh = postRaw(token, "/api/inventory/checks", createBody(999999L));
        assertThat(noWh.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(noWh).path("msg").asText()).contains("仓库不存在");
    }

    @Test
    void permissions() throws Exception {
        String token = admin();
        seed(token);
        String sales = login("sales", "123456");
        String warehouseTok = login("warehouse", "123456");
        String boss = login("boss", "123456");
        // SALES → 403
        mockMvc.perform(get("/api/inventory/checks").header("Authorization", bearer(sales)))
                .andExpect(status().isForbidden());
        MvcResult r = postRaw(sales, "/api/inventory/checks", createBody(warehouse));
        assertThat(r.getResponse().getStatus()).isEqualTo(403);
        // WAREHOUSE → 200
        mockMvc.perform(get("/api/inventory/checks").header("Authorization", bearer(warehouseTok)))
                .andExpect(status().isOk());
        long id = postOk(warehouseTok, "/api/inventory/checks", createBody(warehouse)).asLong();
        JsonNode detail = getOk(warehouseTok, "/api/inventory/checks/" + id);
        long itemA = itemOf(detail, productA).path("id").asLong();
        putOk(warehouseTok, "/api/inventory/checks/" + id + "/items", Map.of("items", List.of(saveItem(itemA, "10"))));
        postOk(warehouseTok, "/api/inventory/checks/" + id + "/audit", "");
        // BOSS 只读：列表 200，新建 403
        mockMvc.perform(get("/api/inventory/checks").header("Authorization", bearer(boss)))
                .andExpect(status().isOk());
        MvcResult rb = postRaw(boss, "/api/inventory/checks", createBody(warehouse));
        assertThat(rb.getResponse().getStatus()).isEqualTo(403);
        // 未登录 → 401
        mockMvc.perform(get("/api/inventory/checks")).andExpect(status().isUnauthorized());
    }

    @Test
    void auditEvictsReportCache() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/inventory/checks", createBody(warehouse)).asLong();
        JsonNode detail = getOk(token, "/api/inventory/checks/" + id);
        long itemA = itemOf(detail, productA).path("id").asLong();
        putOk(token, "/api/inventory/checks/" + id + "/items", Map.of("items", List.of(saveItem(itemA, "10"))));
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/inventory/checks/" + id + "/audit", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
    }

}
