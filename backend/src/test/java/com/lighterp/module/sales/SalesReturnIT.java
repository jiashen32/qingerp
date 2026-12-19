package com.lighterp.module.sales;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * 销售退货单集成测试：可退口径、审核入库成本取原 cost_price、超量拒绝、作废反向出库。
 */
@Transactional
class SalesReturnIT extends ErpBaseIT {

    private long customer;
    private long warehouse;
    private long productA;
    private long productB;

    private void seed(String token) throws Exception {
        customer = createCustomer(token, uniq("RCUS"), "退货客户");
        warehouse = createWarehouse(token, uniq("RWH"), "销售退货仓");
        productA = createProduct(token, uniq("RSKU-A"), "售退商品A", "10", "15", "0", "0");
        productB = createProduct(token, uniq("RSKU-B"), "售退商品B", "20", "30", "0", "0");
        stockIn(warehouse, productA, "20", "10"); // 均价 10
        stockIn(warehouse, productB, "10", "20"); // 均价 20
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

    private long auditedSale(String token, String... items) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerId", customer);
        m.put("warehouseId", warehouse);
        m.put("orderDate", today());
        List<Map<String, Object>> list = new ArrayList<>();
        for (String s : items) {
            String[] p = s.split(",");
            list.add(item(Long.parseLong(p[0]), p[1], p[2]));
        }
        m.put("items", list);
        long id = postOk(token, "/api/sales/orders", m).asLong();
        postOk(token, "/api/sales/orders/" + id + "/audit", "");
        return id;
    }

    private Map<String, Object> returnBody(long sourceId, String date, List<Map<String, Object>> items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sourceOrderId", sourceId);
        m.put("returnDate", date);
        m.put("remark", "测试销售退货");
        m.put("items", items);
        return m;
    }

    @Test
    void returnableItemsCountOnlyEffectiveReturns() throws Exception {
        String token = admin();
        seed(token);
        long saleId = auditedSale(token, productA + ",10,15");
        // 草稿退货 3 → 已退 0，可退 10
        long draftRet = postOk(token, "/api/sales/returns",
                returnBody(saleId, today(), List.of(item(productA, "3", "15")))).asLong();
        JsonNode ret = json(mockMvc.perform(authGet("/api/sales/orders/" + saleId + "/returnable", token))
                .andReturn()).path("data");
        assertThat(ret.size()).isEqualTo(1);
        assertThat(ret.get(0).path("origQty").decimalValue()).isEqualByComparingTo("10");
        assertThat(ret.get(0).path("returnedQty").decimalValue()).isEqualByComparingTo("0");
        assertThat(ret.get(0).path("returnableQty").decimalValue()).isEqualByComparingTo("10");
        // 审核草稿 → 已退 3，可退 7
        postOk(token, "/api/sales/returns/" + draftRet + "/audit", "");
        JsonNode ret2 = json(mockMvc.perform(authGet("/api/sales/orders/" + saleId + "/returnable", token))
                .andReturn()).path("data");
        assertThat(ret2.get(0).path("returnedQty").decimalValue()).isEqualByComparingTo("3");
        assertThat(ret2.get(0).path("returnableQty").decimalValue()).isEqualByComparingTo("7");
        // 详情内 items 也带 returnedQty/returnableQty
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/orders/" + saleId, token)).andReturn()).path("data");
        assertThat(detail.path("items").get(0).path("returnedQty").decimalValue()).isEqualByComparingTo("3");
        assertThat(detail.path("items").get(0).path("returnableQty").decimalValue()).isEqualByComparingTo("7");
    }

    @Test
    void returnRequiresEffectiveSourceAndRejectsOverQtyAndForeignProduct() throws Exception {
        String token = admin();
        seed(token);
        // 草稿销售单 → 400
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerId", customer);
        m.put("warehouseId", warehouse);
        m.put("orderDate", today());
        m.put("items", List.of(item(productA, "5", "15")));
        long draftSale = postOk(token, "/api/sales/orders", m).asLong();
        MvcResult r1 = postRaw(token, "/api/sales/returns",
                returnBody(draftSale, today(), List.of(item(productA, "1", "15"))));
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        long saleId = auditedSale(token, productA + ",10,15");
        // 超量 11 > 10 → 400
        MvcResult r2 = postRaw(token, "/api/sales/returns",
                returnBody(saleId, today(), List.of(item(productA, "11", "15"))));
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r2).path("msg").asText()).contains("可退");
        // 外单商品 → 400
        MvcResult r3 = postRaw(token, "/api/sales/returns",
                returnBody(saleId, today(), List.of(item(productB, "1", "30"))));
        assertThat(r3.getResponse().getStatus()).isEqualTo(400);
        // 未来日期 → 400
        MvcResult r4 = postRaw(token, "/api/sales/returns",
                returnBody(saleId, java.time.LocalDate.now().plusDays(1).toString(), List.of(item(productA, "1", "15"))));
        assertThat(r4.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void auditRestocksAtOriginalCostPriceAndBackfillsCost() throws Exception {
        String token = admin();
        seed(token);
        long saleId = auditedSale(token, productA + ",10,15");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("10");
        // 期间成本变化：再入库 10 件 @ 20 → 均价 15
        stockIn(warehouse, productA, "10", "20");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("15.0000");
        long retId = postOk(token, "/api/sales/returns",
                returnBody(saleId, today(), List.of(item(productA, "4", "15")))).asLong();
        postOk(token, "/api/sales/returns/" + retId + "/audit", "");
        // 退货入库成本取原销售明细 cost_price = 10（非当前均价 15）
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("24");
        // 新均价 = (20*15 + 40)/24 = 14.1667
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("14.1667");
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/returns/" + retId, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(1);
        assertThat(detail.path("items").get(0).path("costPrice").decimalValue()).isEqualByComparingTo("10.0000");
        assertThat(detail.path("items").get(0).path("costAmount").decimalValue()).isEqualByComparingTo("40.00");
        Integer flow = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? AND direction=1",
                Integer.class, retId, BizType.SALES_RETURN.getCode());
        assertThat(flow).isEqualTo(1);
    }

    @Test
    void voidReversesRestockAndFailsWhenStockSoldOut() throws Exception {
        String token = admin();
        seed(token);
        long saleId = auditedSale(token, productA + ",10,15");
        long retId = postOk(token, "/api/sales/returns",
                returnBody(saleId, today(), List.of(item(productA, "4", "15")))).asLong();
        postOk(token, "/api/sales/returns/" + retId + "/audit", "");
        // 库存 14 → 再卖 10 件，剩 4
        stockService.stockOut(com.lighterp.module.inventory.service.StockService.out(warehouse, productA,
                new BigDecimal("10"), BizType.SALES_OUT, 0L, "XS-X", java.time.LocalDate.now(), "测试卖出"));
        // 作废退货需反向出库 4 件，剩 4 恰好够 → 成功，库存 0
        postOk(token, "/api/sales/returns/" + retId + "/void", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("0");
        Integer rev = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND direction=-1 AND remark LIKE '%作废冲销%'", Integer.class, retId, BizType.SALES_RETURN.getCode());
        assertThat(rev).isEqualTo(1);
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/returns/" + retId, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(2);

        // 再次退货再卖空 → 作废 400 整单回滚
        long ret2 = postOk(token, "/api/sales/returns",
                returnBody(saleId, today(), List.of(item(productA, "2", "15")))).asLong();
        postOk(token, "/api/sales/returns/" + ret2 + "/audit", "");
        stockService.stockOut(com.lighterp.module.inventory.service.StockService.out(warehouse, productA,
                new BigDecimal("1"), BizType.SALES_OUT, 0L, "XS-Y", java.time.LocalDate.now(), "测试卖出"));
        MvcResult r = postRaw(token, "/api/sales/returns/" + ret2 + "/void", "");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r).path("msg").asText()).contains("库存不足");
        // 状态仍为已生效，库存未变（剩 1）
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("1");
        mockMvc.perform(authGet("/api/sales/returns/" + ret2, token))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.status").value(1));
    }

    @Test
    void sourceOrderVoidBlockedByReturnsAndDraftOnlyDelete() throws Exception {
        String token = admin();
        seed(token);
        long saleId = auditedSale(token, productA + ",5,15");
        long retId = postOk(token, "/api/sales/returns",
                returnBody(saleId, today(), List.of(item(productA, "2", "15")))).asLong();
        // 原单存在草稿退货 → 作废 400
        MvcResult r1 = postRaw(token, "/api/sales/orders/" + saleId + "/void", "");
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r1).path("msg").asText()).contains("未作废的销售退货单");
        // 草稿退货不可作废、可删除
        MvcResult r2 = postRaw(token, "/api/sales/returns/" + retId + "/void", "");
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        mockMvc.perform(delete("/api/sales/returns/" + retId).header("Authorization", bearer(token)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        // 删除后原单可作废
        postOk(token, "/api/sales/orders/" + saleId + "/void", "");
    }

    @Test
    void returnFieldsFixedFromSourceOrder() throws Exception {
        String token = admin();
        seed(token);
        long saleId = auditedSale(token, productA + ",5,15");
        Map<String, Object> body = returnBody(saleId, today(), List.of(item(productA, "1", "12")));
        body.put("customerId", 999999L);
        body.put("warehouseId", 999999L);
        body.put("totalAmount", 1);
        long retId = postOk(token, "/api/sales/returns", body).asLong();
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/returns/" + retId, token)).andReturn()).path("data");
        assertThat(detail.path("customerId").asLong()).isEqualTo(customer);
        assertThat(detail.path("warehouseId").asLong()).isEqualTo(warehouse);
        assertThat(detail.path("returnNo").asText()).matches("XT\\d{8}\\d{4}");
        assertThat(detail.path("totalQty").decimalValue()).isEqualByComparingTo("1");
        assertThat(detail.path("totalAmount").decimalValue()).isEqualByComparingTo("12.00");
    }

    @Test
    void listFiltersAndPermissions() throws Exception {
        String token = admin();
        seed(token);
        long saleId = auditedSale(token, productA + ",5,15");
        postOk(token, "/api/sales/returns", returnBody(saleId, today(), List.of(item(productA, "1", "15"))));
        mockMvc.perform(authGet("/api/sales/returns?status=0&keyword=测试", token))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.total")
                        .value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
        String purchaser = login("purchaser", "123456");
        mockMvc.perform(get("/api/sales/returns").header("Authorization", bearer(purchaser)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
    }

    @Test
    void auditAndVoidEvictReportCache() throws Exception {
        String token = admin();
        seed(token);
        long saleId = auditedSale(token, productA + ",10,15");
        long retId = postOk(token, "/api/sales/returns",
                returnBody(saleId, today(), List.of(item(productA, "2", "15")))).asLong();
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/sales/returns/" + retId + "/audit", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
        redisService.set(com.lighterp.common.CacheKeys.dashboard(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        redisService.set(com.lighterp.common.CacheKeys.brief(), "x", 120, java.util.concurrent.TimeUnit.SECONDS);
        postOk(token, "/api/sales/returns/" + retId + "/void", "");
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.dashboard())).isFalse();
        assertThat(redisService.hasKey(com.lighterp.common.CacheKeys.brief())).isFalse();
    }

}
