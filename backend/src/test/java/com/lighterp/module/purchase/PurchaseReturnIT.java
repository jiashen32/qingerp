package com.lighterp.module.purchase;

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
 * 采购退货单集成测试：可退明细、审核出库、超量拒绝、作废回补、原单作废依赖。
 */
@Transactional
class PurchaseReturnIT extends ErpBaseIT {

    private long supplier;
    private long warehouse;
    private long productA;
    private long productB;

    private void seed(String token) throws Exception {
        supplier = createSupplier(token, uniq("RSUP"), "退货供应商");
        warehouse = createWarehouse(token, uniq("RWH"), "退货仓库");
        productA = createProduct(token, uniq("RSKU-A"), "退货商品A", "10", "15", "0", "0");
        productB = createProduct(token, uniq("RSKU-B"), "退货商品B", "20", "30", "0", "0");
    }

    private String today() {
        return java.time.LocalDate.now().toString();
    }

    private long auditedOrder(String token, String qtyA, String priceA) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("supplierId", supplier);
        m.put("warehouseId", warehouse);
        m.put("orderDate", today());
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(item(productA, qtyA, priceA));
        m.put("items", items);
        long id = postOk(token, "/api/purchase/orders", m).asLong();
        postOk(token, "/api/purchase/orders/" + id + "/audit", "");
        return id;
    }

    private Map<String, Object> item(long productId, String qty, String price) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal(qty));
        it.put("price", new BigDecimal(price));
        return it;
    }

    private Map<String, Object> returnBody(long sourceId, String date, Map<String, Object>... items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sourceOrderId", sourceId);
        m.put("returnDate", date);
        m.put("remark", "测试采购退货");
        m.put("items", items == null ? List.of() : List.of(items));
        return m;
    }

    @Test
    void returnableItemsReflectOriginalAndReturnedQty() throws Exception {
        String token = admin();
        seed(token);
        long orderId = auditedOrder(token, "10", "10");
        // 创建草稿退货 3 件 → 可退仍为 10（草稿不计）
        long retId = postOk(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productA, "3", "10"))).asLong();
        JsonNode ret = json(mockMvc.perform(authGet("/api/purchase/orders/" + orderId + "/returnable", token))
                .andReturn()).path("data");
        assertThat(ret.size()).isEqualTo(1);
        assertThat(ret.get(0).path("origQty").decimalValue()).isEqualByComparingTo("10");
        assertThat(ret.get(0).path("returnedQty").decimalValue()).isEqualByComparingTo("0");
        assertThat(ret.get(0).path("returnableQty").decimalValue()).isEqualByComparingTo("10");
        // 审核后 → 已退 3，可退 7
        postOk(token, "/api/purchase/returns/" + retId + "/audit", "");
        JsonNode ret2 = json(mockMvc.perform(authGet("/api/purchase/orders/" + orderId + "/returnable", token))
                .andReturn()).path("data");
        assertThat(ret2.get(0).path("returnedQty").decimalValue()).isEqualByComparingTo("3");
        assertThat(ret2.get(0).path("returnableQty").decimalValue()).isEqualByComparingTo("7");
    }

    @Test
    void returnRequiresEffectiveSourceAndOverReturnRejected() throws Exception {
        String token = admin();
        seed(token);
        // 草稿采购单 → 退货 400
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("supplierId", supplier);
        m.put("warehouseId", warehouse);
        m.put("orderDate", today());
        m.put("items", List.of(item(productA, "5", "10")));
        long draftOrder = postOk(token, "/api/purchase/orders", m).asLong();
        MvcResult r1 = postRaw(token, "/api/purchase/returns",
                returnBody(draftOrder, today(), item(productA, "1", "10")));
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        // 已生效单：超量退货 11 > 10 → 400
        long orderId = auditedOrder(token, "10", "10");
        MvcResult r2 = postRaw(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productA, "11", "10")));
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        // 退货商品不在原单 → 400
        MvcResult r3 = postRaw(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productB, "1", "10")));
        assertThat(r3.getResponse().getStatus()).isEqualTo(400);
        // 正常创建草稿 4 件并审核；再开 7 件草稿 → 4+7>10，创建时即拒绝（400 含「可退」）
        long ret4 = postOk(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productA, "4", "10"))).asLong();
        postOk(token, "/api/purchase/returns/" + ret4 + "/audit", "");
        MvcResult r4 = postRaw(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productA, "7", "10")));
        assertThat(r4.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r4).path("msg").asText()).contains("可退");
    }

    @Test
    void returnFieldsFixedFromSourceAndAuditRecomputesTotals() throws Exception {
        String token = admin();
        seed(token);
        long orderId = auditedOrder(token, "10", "10");
        Map<String, Object> body = returnBody(orderId, today(), item(productA, "2", "9.5"));
        // 客户端伪造供应商/仓库/金额
        body.put("supplierId", 999999L);
        body.put("warehouseId", 999999L);
        body.put("totalAmount", 1);
        long retId = postOk(token, "/api/purchase/returns", body).asLong();
        JsonNode detail = json(mockMvc.perform(authGet("/api/purchase/returns/" + retId, token))
                .andReturn()).path("data");
        assertThat(detail.path("supplierId").asLong()).isEqualTo(supplier);
        assertThat(detail.path("warehouseId").asLong()).isEqualTo(warehouse);
        assertThat(detail.path("returnNo").asText()).matches("CT\\d{8}\\d{4}");
        assertThat(detail.path("totalQty").decimalValue()).isEqualByComparingTo("2");
        assertThat(detail.path("totalAmount").decimalValue()).isEqualByComparingTo("19.00");
        assertThat(detail.path("status").asInt()).isZero();
    }

    @Test
    void auditShipsOutAtCurrentAvgCostAndVoidRestocksAtRecordedCost() throws Exception {
        String token = admin();
        seed(token);
        // 入库两次：10@10 + 10@12 → 均价 11
        long orderId = auditedOrder(token, "10", "10");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("supplierId", supplier);
        m.put("warehouseId", warehouse);
        m.put("orderDate", today());
        m.put("items", List.of(item(productA, "10", "12")));
        long order2 = postOk(token, "/api/purchase/orders", m).asLong();
        postOk(token, "/api/purchase/orders/" + order2 + "/audit", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("20");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("11.0000");

        long retId = postOk(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productA, "4", "10"))).asLong();
        postOk(token, "/api/purchase/returns/" + retId + "/audit", "");
        // 库存减 4，均价不变；流水 采购退货 biz_type=2 direction=-1
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("16");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("11.0000");
        Integer flow = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND direction=-1 AND product_id=?", Integer.class, retId, BizType.PURCHASE_RETURN.getCode(), productA);
        assertThat(flow).isEqualTo(1);
        JsonNode detail = json(mockMvc.perform(authGet("/api/purchase/returns/" + retId, token)).andReturn()).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(1);
        assertThat(detail.path("items").get(0).path("costPrice").decimalValue()).isEqualByComparingTo("11.0000");
        assertThat(detail.path("items").get(0).path("costAmount").decimalValue()).isEqualByComparingTo("44.00");

        // 期间再入库 10@14 → 均价变化；作废退货应按记录成本 11 回补 4 件
        Map<String, Object> m2 = new LinkedHashMap<>();
        m2.put("supplierId", supplier);
        m2.put("warehouseId", warehouse);
        m2.put("orderDate", today());
        m2.put("items", List.of(item(productA, "10", "14")));
        long order3 = postOk(token, "/api/purchase/orders", m2).asLong();
        postOk(token, "/api/purchase/orders/" + order3 + "/audit", "");
        BigDecimal avgBeforeVoid = stockAvg(warehouse, productA);
        assertThat(avgBeforeVoid).isNotEqualByComparingTo("11.0000");
        postOk(token, "/api/purchase/returns/" + retId + "/void", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("30");
        // 按 11 入库：新均价 = (26*avg + 44)/30
        BigDecimal expectedAvg = avgBeforeVoid.multiply(new BigDecimal("26")).add(new BigDecimal("44"))
                .divide(new BigDecimal("30"), 4, java.math.RoundingMode.HALF_UP);
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo(expectedAvg);
        Integer rev = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE biz_id=? AND biz_type=? "
                + "AND direction=1 AND remark LIKE '%作废冲销%'", Integer.class, retId, BizType.PURCHASE_RETURN.getCode());
        assertThat(rev).isEqualTo(1);
    }

    @Test
    void voidRejectedForDraftAndSourceOrderVoidBlockedByDraftOrEffectiveReturn() throws Exception {
        String token = admin();
        seed(token);
        long orderId = auditedOrder(token, "10", "10");
        long draftRet = postOk(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productA, "2", "10"))).asLong();
        // 草稿退货不能作废 → 400
        MvcResult r1 = postRaw(token, "/api/purchase/returns/" + draftRet + "/void", "");
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        // 原单存在草稿退货 → 作废 400
        MvcResult r2 = postRaw(token, "/api/purchase/orders/" + orderId + "/void", "");
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r2).path("msg").asText()).contains("未作废的采购退货单");
        // 删除草稿退货后原单可作废
        mockMvc.perform(delete("/api/purchase/returns/" + draftRet).header("Authorization", bearer(token)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        // 新建并审核退货 → 原单仍有已生效退货 → 仍不可作废
        long effRet = postOk(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productA, "2", "10"))).asLong();
        postOk(token, "/api/purchase/returns/" + effRet + "/audit", "");
        MvcResult r3 = postRaw(token, "/api/purchase/orders/" + orderId + "/void", "");
        assertThat(r3.getResponse().getStatus()).isEqualTo(400);
        // 作废退货单后原单可作废
        postOk(token, "/api/purchase/returns/" + effRet + "/void", "");
        MvcResult r4 = postRaw(token, "/api/purchase/orders/" + orderId + "/void", "");
        assertThat(r4.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void returnAuditFailsWhenStockInsufficient() throws Exception {
        String token = admin();
        seed(token);
        long orderId = auditedOrder(token, "10", "10");
        long retId = postOk(token, "/api/purchase/returns",
                returnBody(orderId, today(), item(productA, "3", "10"))).asLong();
        // 把库存卖掉 8 件，剩 2 → 退货 3 件库存不足
        stockService.stockOut(com.lighterp.module.inventory.service.StockService.out(warehouse, productA,
                new BigDecimal("8"), BizType.SALES_OUT, 0L, "XS-T", java.time.LocalDate.now(), "测试卖出"));
        MvcResult r = postRaw(token, "/api/purchase/returns/" + retId + "/audit", "");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r).path("msg").asText()).contains("库存不足");
        // 整单回滚：状态仍草稿，库存未变
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("2");
        mockMvc.perform(authGet("/api/purchase/returns/" + retId, token))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.status").value(0));
    }

    @Test
    void returnListFiltersAndPermissions() throws Exception {
        String token = admin();
        seed(token);
        long orderId = auditedOrder(token, "10", "10");
        postOk(token, "/api/purchase/returns", returnBody(orderId, today(), item(productA, "2", "10")));
        mockMvc.perform(authGet("/api/purchase/returns?status=0&keyword=测试", token))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.total")
                        .value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
        // SALES 无采购退货权限 → 403
        String sales = login("sales", "123456");
        mockMvc.perform(get("/api/purchase/returns").header("Authorization", bearer(sales)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
    }
}
