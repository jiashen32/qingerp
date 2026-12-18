package com.lighterp.module.sales;

import com.lighterp.common.enums.BizType;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 销售全链路集成测试：采购入库 → 销售出库（成本回填）→ 退货 → 作废 → 收款，库存与流水一致。
 */
@Transactional
class SalesFlowIT extends ErpBaseIT {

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

    @Test
    void purchaseThenSaleThenReturnFlowMatchesStockAndCost() throws Exception {
        String token = admin();
        long supplier = createSupplier(token, uniq("FLSUP"), "链路供应商");
        long customer = createCustomer(token, uniq("FLCUS"), "链路客户");
        long warehouse = createWarehouse(token, uniq("FLWH"), "链路仓库");
        long product = createProduct(token, uniq("FLSKU"), "链路商品", "10", "15", "0", "0");

        // 采购两次入库：10@10 + 10@14 → 均价 12
        for (String price : new String[]{"10", "14"}) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("supplierId", supplier);
            m.put("warehouseId", warehouse);
            m.put("orderDate", today());
            m.put("items", List.of(item(product, "10", price)));
            long po = postOk(token, "/api/purchase/orders", m).asLong();
            postOk(token, "/api/purchase/orders/" + po + "/audit", "");
        }
        assertThat(stockQty(warehouse, product)).isEqualByComparingTo("20");
        assertThat(stockAvg(warehouse, product)).isEqualByComparingTo("12.0000");

        // 销售 6 件 @ 20：成本按 12 回填，金额 120
        Map<String, Object> so = new LinkedHashMap<>();
        so.put("customerId", customer);
        so.put("warehouseId", warehouse);
        so.put("orderDate", today());
        so.put("items", List.of(item(product, "6", "20")));
        long saleId = postOk(token, "/api/sales/orders", so).asLong();
        postOk(token, "/api/sales/orders/" + saleId + "/audit", "");
        assertThat(stockQty(warehouse, product)).isEqualByComparingTo("14");
        // 校验明细成本回填
        Map<String, Object> costRow = jdbcTemplate.queryForMap("SELECT cost_price, cost_amount FROM sal_order_item WHERE order_id=?", saleId);
        assertThat((BigDecimal) costRow.get("cost_price")).isEqualByComparingTo("12.0000");
        assertThat((BigDecimal) costRow.get("cost_amount")).isEqualByComparingTo("72.00");

        // 销售退货 2 件 @ 20：按原成本 12 入库
        Map<String, Object> sr = new LinkedHashMap<>();
        sr.put("sourceOrderId", saleId);
        sr.put("returnDate", today());
        sr.put("items", List.of(item(product, "2", "20")));
        long saleRet = postOk(token, "/api/sales/returns", sr).asLong();
        postOk(token, "/api/sales/returns/" + saleRet + "/audit", "");
        assertThat(stockQty(warehouse, product)).isEqualByComparingTo("16");
        assertThat(stockAvg(warehouse, product)).isEqualByComparingTo("12.0000");

        // 收款 80（总应收 120 − 退货 40 = 80）
        postOk(token, "/api/sales/orders/" + saleId + "/receipts", Map.of("amount", 80, "method", 1));
        // 流水净和 = 库存
        BigDecimal sum = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(CASE WHEN direction=1 THEN quantity ELSE -quantity END),0) FROM inv_flow "
                        + "WHERE warehouse_id=? AND product_id=?", BigDecimal.class, warehouse, product);
        assertThat(sum).isEqualByComparingTo("16");
        // 流水类型计数：采购入库 2、销售出库 1、销售退货 1
        Integer saleOutFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE warehouse_id=? AND "
                + "product_id=? AND biz_type=? AND direction=-1", Integer.class, warehouse, product, BizType.SALES_OUT.getCode());
        assertThat(saleOutFlows).isEqualTo(1);
        Integer saleRetFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE warehouse_id=? AND "
                + "product_id=? AND biz_type=? AND direction=1", Integer.class, warehouse, product, BizType.SALES_RETURN.getCode());
        assertThat(saleRetFlows).isEqualTo(1);
    }
}
