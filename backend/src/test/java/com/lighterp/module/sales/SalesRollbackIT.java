package com.lighterp.module.sales;

import com.lighterp.common.CacheKeys;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 销售单审核失败回滚测试（非事务，验证真实事务回滚）：
 * 明细 A 5 件（库存足够）+ B 11 件（库存不足）→ 审核 400 后整单回滚：A 库存仍 20、无新增流水、单据状态仍为草稿。
 * 注意：不加 @Transactional；@AfterEach 用 JdbcTemplate 清理本用例数据并清 Redis key。
 */
class SalesRollbackIT extends ErpBaseIT {

    @Autowired
    private TransactionTemplate txTemplate;

    private long customerId;
    private long warehouseId;
    private long productA;
    private long productB;
    private final List<Long> orderIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (Long id : orderIds) {
            try {
                jdbcTemplate.update("DELETE FROM inv_flow WHERE biz_id = ? AND biz_type = 3", id);
                jdbcTemplate.update("DELETE FROM sal_order_item WHERE order_id = ?", id);
                jdbcTemplate.update("DELETE FROM sal_order WHERE id = ?", id);
            } catch (RuntimeException ignored) {
                // 清理容错
            }
        }
        if (warehouseId > 0) {
            jdbcTemplate.update("DELETE FROM inv_flow WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM inv_stock WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM bas_warehouse WHERE id = ?", warehouseId);
        }
        if (productA > 0) {
            jdbcTemplate.update("DELETE FROM bas_product WHERE id = ?", productA);
            redisService.deleteQuietly(CacheKeys.stockDetail(productA));
        }
        if (productB > 0) {
            jdbcTemplate.update("DELETE FROM bas_product WHERE id = ?", productB);
            redisService.deleteQuietly(CacheKeys.stockDetail(productB));
        }
        if (customerId > 0) {
            jdbcTemplate.update("DELETE FROM bas_customer WHERE id = ?", customerId);
        }
        if (warehouseId > 0) {
            if (productA > 0) {
                redisService.deleteQuietly(CacheKeys.stock(warehouseId, productA));
            }
            if (productB > 0) {
                redisService.deleteQuietly(CacheKeys.stock(warehouseId, productB));
            }
        }
        redisService.deleteQuietly(CacheKeys.warehouses(), CacheKeys.categories());
    }

    @Test
    void insufficientStockOnSecondLineRollsBackWholeOrder() throws Exception {
        String token = admin();
        customerId = createCustomer(token, uniq("RBCUS"), "回滚客户");
        warehouseId = createWarehouse(token, uniq("RBWH"), "回滚仓");
        productA = createProduct(token, uniq("RBSKU-A"), "回滚商品A", "10", "15", "0", "0");
        productB = createProduct(token, uniq("RBSKU-B"), "回滚商品B", "20", "30", "0", "0");

        // 初始库存：A 20 @ 10；B 10 @ 20（独立事务提交）
        txTemplate.executeWithoutResult(s -> {
            stockIn(warehouseId, productA, "20", "10");
            stockIn(warehouseId, productB, "10", "20");
        });
        // 明细 A 5 + B 11（B 不足）
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerId", customerId);
        m.put("warehouseId", warehouseId);
        m.put("orderDate", LocalDate.now().toString());
        List<Map<String, Object>> items = new ArrayList<>();
        for (Object[] pair : new Object[][]{{productA, "5", "15"}, {productB, "11", "30"}}) {
            Map<String, Object> it = new LinkedHashMap<>();
            it.put("productId", pair[0]);
            it.put("qty", new BigDecimal((String) pair[1]));
            it.put("price", new BigDecimal((String) pair[2]));
            items.add(it);
        }
        m.put("items", items);
        long orderId = postOk(token, "/api/sales/orders", m).asLong();
        orderIds.add(orderId);

        MvcResult r = postRaw(token, "/api/sales/orders/" + orderId + "/audit", "");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        String msg = json(r).path("msg").asText();
        assertThat(msg).contains("回滚商品B").contains("当前 10").contains("需要 11");

        // 整单回滚：A 库存仍 20（第一行出库 5 被回滚），B 仍 10
        assertThat(stockQty(warehouseId, productA)).isEqualByComparingTo("20");
        assertThat(stockQty(warehouseId, productB)).isEqualByComparingTo("10");
        assertThat(stockAvg(warehouseId, productA)).isEqualByComparingTo("10.0000");
        // 无新增流水（各只有 1 条初始化入库）
        assertThat(flowCount(warehouseId, productA)).isEqualTo(1);
        assertThat(flowCount(warehouseId, productB)).isEqualTo(1);
        Integer saleFlows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM inv_flow WHERE biz_type = 3 AND biz_id = ?", Integer.class, orderId);
        assertThat(saleFlows).isZero();
        // 单据状态仍为草稿，明细未回填成本
        Integer status = jdbcTemplate.queryForObject("SELECT status FROM sal_order WHERE id = ?", Integer.class, orderId);
        assertThat(status).isZero();
        Integer costFilled = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sal_order_item WHERE order_id = ? AND cost_price IS NOT NULL", Integer.class, orderId);
        assertThat(costFilled).isZero();
    }
}
