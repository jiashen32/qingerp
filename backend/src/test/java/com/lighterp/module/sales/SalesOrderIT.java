package com.lighterp.module.sales;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.enums.BizType;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 销售出库单集成测试：草稿、审核出库与成本回填、库存不足整单回滚、作废、收款、权限。
 */
@Transactional
class SalesOrderIT extends ErpBaseIT {

    private long customer;
    private long warehouse;
    private long productA;
    private long productB;

    private void seed(String token) throws Exception {
        customer = createCustomer(token, uniq("CUS"), "测试客户");
        warehouse = createWarehouse(token, uniq("SWH"), "销售仓库");
        productA = createProduct(token, uniq("SSKU-A"), "销售商品A", "10", "15", "0", "0");
        productB = createProduct(token, uniq("SSKU-B"), "销售商品B", "20", "30", "0", "0");
        // 初始库存：A 20 件 均价 10；B 10 件 均价 20
        stockIn(warehouse, productA, "10", "10");
        stockIn(warehouse, productA, "10", "10");
        stockIn(warehouse, productB, "10", "20");
    }

    private String today() {
        return java.time.LocalDate.now().toString();
    }

    private Map<String, Object> item(long productId, String qty, String price) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal(qty));
        it.put("price", new BigDecimal(price));
        return it;
    }

    private Map<String, Object> orderBody(long customerId, long warehouseId, String... items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerId", customerId);
        m.put("warehouseId", warehouseId);
        m.put("orderDate", today());
        m.put("remark", "测试销售单");
        List<Map<String, Object>> list = new ArrayList<>();
        for (String s : items) {
            String[] p = s.split(",");
            list.add(item(Long.parseLong(p[0]), p[1], p[2]));
        }
        m.put("items", list);
        return m;
    }

    @Test
    void createDraftDoesNotTouchStockAndServerRecalculatesTotals() throws Exception {
        String token = admin();
        seed(token);
        Map<String, Object> body = orderBody(customer, warehouse, productA + ",5,15", productB + ",2,30.5");
        body.put("totalAmount", 1);
        long id = postOk(token, "/api/sales/orders", body).asLong();
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("orderNo").asText()).matches("XS\\d{8}\\d{4}");
        assertThat(detail.path("status").asInt()).isZero();
        assertThat(detail.path("totalQty").decimalValue()).isEqualByComparingTo("7");
        assertThat(detail.path("totalAmount").decimalValue()).isEqualByComparingTo("136.00");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("20");
        assertThat(flowCount(warehouse, productA)).isEqualTo(2);
    }

    @Test
    void auditShipsOutAndBackfillsCostPriceAndCostAmount() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",5,15")).asLong();
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("15");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("10.0000");
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(1);
        JsonNode it = detail.path("items").get(0);
        assertThat(it.path("costPrice").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(it.path("costAmount").decimalValue()).isEqualByComparingTo("50.00");
        // 流水 销售出库 biz_type=3 direction=-1 price=均价
        BigDecimal flowPrice = jdbcTemplate.queryForObject("SELECT price FROM inv_flow WHERE biz_type=? AND biz_id=? "
                + "AND direction=-1 AND product_id=?", BigDecimal.class, BizType.SALES_OUT.getCode(), id, productA);
        assertThat(flowPrice).isEqualByComparingTo("10.0000");
    }

    @Test
    void auditInsufficientStockRollsBackWholeOrder() throws Exception {
        String token = admin();
        seed(token);
        // A 库存 20，B 库存 10；明细 A 5 + B 11 → B 不足 → 400 含商品名与当前/需要数量
        // （完整回滚验证见非事务类 SalesRollbackIT；本用例在测试事务中只验证拒绝与状态）
        long id = postOk(token, "/api/sales/orders",
                orderBody(customer, warehouse, productA + ",5,15", productB + ",11,30")).asLong();
        MvcResult r = postRaw(token, "/api/sales/orders/" + id + "/audit", "");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        String msg = json(r).path("msg").asText();
        assertThat(msg).contains("销售商品B").contains("当前 10").contains("需要 11");
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isZero();
    }

    @Test
    void duplicateAuditRejected() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",5,15")).asLong();
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
        MvcResult dup = postRaw(token, "/api/sales/orders/" + id + "/audit", "");
        assertThat(dup.getResponse().getStatus()).isIn(400, 409);
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("15");
    }

    @Test
    void voidRestocksAtOriginalCostAndRejectsWhenReceived() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",5,15")).asLong();
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
        // 期间成本变化：再入库 10 件 @ 20 → 库存 25，均价 (15*10+200)/25 = 14
        stockIn(warehouse, productA, "10", "20");
        BigDecimal avgBeforeVoid = stockAvg(warehouse, productA);
        assertThat(avgBeforeVoid).isEqualByComparingTo("14.0000");
        postOk(token, "/api/sales/orders/" + id + "/void", "");
        // 按原出库成本 10 回补 5 件：均价 = (25*14 + 50)/30 = 13.3333
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("30");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("13.3333");
        Integer rev = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND direction=1 AND remark LIKE '%作废冲销%'", Integer.class, id, BizType.SALES_OUT.getCode());
        assertThat(rev).isEqualTo(1);
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(2);

        // 已收款不可作废
        long id2 = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",2,15")).asLong();
        postOk(token, "/api/sales/orders/" + id2 + "/audit", "");
        postOk(token, "/api/sales/orders/" + id2 + "/receipts", Map.of("amount", 10, "method", 3));
        MvcResult r = postRaw(token, "/api/sales/orders/" + id2 + "/void", "");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r).path("msg").asText()).contains("已收款");
    }

    @Test
    void receiptUpdatesReceivedAmountAndRejectsOverReceiveAndDraft() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",4,15")).asLong();
        // 草稿收款 → 400
        MvcResult draft = postRaw(token, "/api/sales/orders/" + id + "/receipts", Map.of("amount", 10));
        assertThat(draft.getResponse().getStatus()).isEqualTo(400);
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
        // 部分收款 20
        postOk(token, "/api/sales/orders/" + id + "/receipts", Map.of("amount", 20, "method", 2, "payDate", today()));
        // 超额 → 400
        MvcResult over = postRaw(token, "/api/sales/orders/" + id + "/receipts", Map.of("amount", 50, "method", 1));
        assertThat(over.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(over).path("msg").asText()).contains("超过未收金额");
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/orders/" + id, token)).andReturn()).path("data");
        assertThat(detail.path("receivedAmount").decimalValue()).isEqualByComparingTo("20.00");
        assertThat(detail.path("payments").size()).isEqualTo(1);
        assertThat(detail.path("payments").get(0).path("type").asInt()).isEqualTo(1);
        assertThat(detail.path("payments").get(0).path("paymentNo").asText()).startsWith("SK");
        assertThat(detail.path("payments").get(0).path("partnerId").asLong()).isEqualTo(customer);
        // 负数金额校验
        MvcResult neg = postRaw(token, "/api/sales/orders/" + id + "/receipts", Map.of("amount", -5));
        assertThat(neg.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void effectiveOrderCannotBeEditedOrDeletedAndDraftCan() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",1,15")).asLong();
        // 草稿可修改
        clearRepeat();
        mockMvc.perform(put("/api/sales/orders/" + id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonOf(orderBody(customer, warehouse, productA + ",2,15"))))
                .andExpect(status().isOk());
        mockMvc.perform(authGet("/api/sales/orders/" + id, token))
                .andExpect(jsonPath("$.data.totalQty").value(2));
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
        clearRepeat();
        mockMvc.perform(put("/api/sales/orders/" + id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonOf(orderBody(customer, warehouse, productA + ",3,15"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/sales/orders/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
        // 草稿删除后详情 404
        long draft2 = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",1,15")).asLong();
        mockMvc.perform(delete("/api/sales/orders/" + draft2).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(authGet("/api/sales/orders/" + draft2, token))
                .andExpect(status().isNotFound());
    }

    @Test
    void multipleLinesSameProductKeepAverageCost() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/sales/orders",
                orderBody(customer, warehouse, productA + ",3,15", productA + ",2,14")).asLong();
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
        JsonNode items = json(mockMvc.perform(authGet("/api/sales/orders/" + id, token)).andReturn()).path("data").path("items");
        assertThat(items.size()).isEqualTo(2);
        assertThat(items.get(0).path("costPrice").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(items.get(1).path("costPrice").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("15");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("10.0000");
    }

    @Test
    void permissionsAndPageFilters() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",1,15")).asLong();
        String purchaser = login("purchaser", "123456");
        String sales = login("sales", "123456");
        String warehouseTok = login("warehouse", "123456");
        // PURCHASER 创建销售单 → 403
        MvcResult r = postRaw(purchaser, "/api/sales/orders", orderBody(customer, this.warehouse, productA + ",1,15"));
        assertThat(r.getResponse().getStatus()).isEqualTo(403);
        // SALES 审核 → 200
        postOk(sales, "/api/sales/orders/" + id + "/audit", "");
        // WAREHOUSE 审核 → 403
        long id2 = postOk(sales, "/api/sales/orders", orderBody(customer, this.warehouse, productA + ",1,15")).asLong();
        MvcResult rw = postRaw(warehouseTok, "/api/sales/orders/" + id2 + "/audit", "");
        assertThat(rw.getResponse().getStatus()).isEqualTo(403);
        // SALES 列表 → 200；PURCHASER 列表 → 403
        mockMvc.perform(get("/api/sales/orders").header("Authorization", bearer(sales)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/sales/orders").header("Authorization", bearer(purchaser)))
                .andExpect(status().isForbidden());
        // SALES 角色被强制只看到收款记录（无权限看付款）→ finance 查询由 T8 验证，此处验证 SALES 可看销售单列表
        mockMvc.perform(authGet("/api/sales/orders?status=1&keyword=测试", sales))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
        // 无 token → 401
        postNoAuth("/api/sales/orders", orderBody(customer, this.warehouse, productA + ",1,15"));
        MvcResult noAuth = postNoAuth("/api/sales/orders", orderBody(customer, this.warehouse, productA + ",1,15"));
        assertThat(noAuth.getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void auditAndVoidEvictReportCache() throws Exception {
        String token = admin();
        seed(token);
        long id = postOk(token, "/api/sales/orders", orderBody(customer, warehouse, productA + ",5,15")).asLong();
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/sales/orders/" + id + "/void", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
    }

}
