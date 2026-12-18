package com.lighterp.module.purchase;


import com.lighterp.common.enums.BizType;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 采购 → 库存联动集成测试：入库、退货、作废全链路，流水与库存一致。
 */
@Transactional
class PurchaseFlowIT extends ErpBaseIT {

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

    private Map<String, Object> orderBody(long supplierId, long warehouseId, List<Map<String, Object>> items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("supplierId", supplierId);
        m.put("warehouseId", warehouseId);
        m.put("orderDate", today());
        m.put("items", items);
        return m;
    }

    @Test
    void fullPurchaseFlowMatchesStockAndFlows() throws Exception {
        String token = admin();
        long supplier = createSupplier(token, uniq("FSUP"), "链路供应商");
        long warehouse = createWarehouse(token, uniq("FWH"), "链路仓库");
        long productA = createProduct(token, uniq("FSKU-A"), "链路商品A", "10", "15", "0", "0");
        long productB = createProduct(token, uniq("FSKU-B"), "链路商品B", "20", "30", "0", "0");

        // 1) 建两张草稿：不改变库存
        List<Map<String, Object>> items1 = new ArrayList<>();
        items1.add(item(productA, "10", "10"));
        items1.add(item(productB, "5", "20"));
        long order1 = postOk(token, "/api/purchase/orders", orderBody(supplier, warehouse, items1)).asLong();
        assertThat(flowCount(warehouse, productA)).isZero();

        // 2) 审核第一张：入库
        postOk(token, "/api/purchase/orders/" + order1 + "/audit", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("10");
        assertThat(stockQty(warehouse, productB)).isEqualByComparingTo("5");

        // 3) 第二张不同价入库 → 移动加权
        List<Map<String, Object>> items2 = new ArrayList<>();
        items2.add(item(productA, "10", "14"));
        long order2 = postOk(token, "/api/purchase/orders", orderBody(supplier, warehouse, items2)).asLong();
        postOk(token, "/api/purchase/orders/" + order2 + "/audit", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("20");
        assertThat(stockAvg(warehouse, productA)).isEqualByComparingTo("12.0000");

        // 4) 对第一张单退货 4 件（按均价 12 出库）
        Map<String, Object> retBody = new LinkedHashMap<>();
        retBody.put("sourceOrderId", order1);
        retBody.put("returnDate", today());
        List<Map<String, Object>> retItems = new ArrayList<>();
        retItems.add(item(productA, "4", "10"));
        retBody.put("items", retItems);
        long retId = postOk(token, "/api/purchase/returns", retBody).asLong();
        postOk(token, "/api/purchase/returns/" + retId + "/audit", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("16");

        // 5) 校验库存 = Σ流水（按方向）
        BigDecimal flowSum = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(CASE WHEN direction=1 THEN quantity ELSE -quantity END),0) FROM inv_flow "
                        + "WHERE warehouse_id=? AND product_id=?", BigDecimal.class, warehouse, productA);
        assertThat(flowSum).isEqualByComparingTo("16");

        // 6) 第一张单仍有生效退货 → 不可作废；作废退货单后可作废
        com.fasterxml.jackson.databind.JsonNode detail = json(mockMvc.perform(authGet("/api/purchase/orders/" + order1, token))
                .andReturn()).path("data");
        assertThat(detail.path("items").get(0).path("returnedQty").decimalValue()).isEqualByComparingTo("4");
        assertThat(detail.path("items").get(0).path("returnableQty").decimalValue()).isEqualByComparingTo("6");
        postOk(token, "/api/purchase/returns/" + retId + "/void", "");
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("20");
        postOk(token, "/api/purchase/orders/" + order1 + "/void", "");
        // 第一张单的 10 件被冲销，第二张单的 10 件保留
        assertThat(stockQty(warehouse, productA)).isEqualByComparingTo("10");
        assertThat(stockQty(warehouse, productB)).isEqualByComparingTo("0");

        // 7) 流水统计：采购入库流水条数 = 2 入库 + 1 冲销；采购退货 1 出库 + 1 冲销回补
        Integer inFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE warehouse_id=? AND "
                + "product_id=? AND biz_type=? AND direction=1", Integer.class, warehouse, productA, BizType.PURCHASE_IN.getCode());
        assertThat(inFlows).isEqualTo(2);
        Integer retFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE warehouse_id=? AND "
                + "product_id=? AND biz_type=?", Integer.class, warehouse, productA, BizType.PURCHASE_RETURN.getCode());
        assertThat(retFlows).isEqualTo(2);
        // 8) 最终库存与流水总和一致
        BigDecimal finalSum = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(CASE WHEN direction=1 THEN quantity ELSE -quantity END),0) FROM inv_flow "
                        + "WHERE warehouse_id=? AND product_id=?", BigDecimal.class, warehouse, productA);
        assertThat(finalSum).isEqualByComparingTo("10");
    }
}
