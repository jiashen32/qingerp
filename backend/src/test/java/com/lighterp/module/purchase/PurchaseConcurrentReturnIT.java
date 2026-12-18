package com.lighterp.module.purchase;

import com.lighterp.common.CacheKeys;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 并发退货测试（非事务）：原采购单 10 件，两张各退 6 件的草稿并发生效 → 仅一张成功（锁原单行复核可退数量），
 * 另一张 400 含「可退」；库存回落到 4，流水与库存一致。
 * 注意：不加 @Transactional；@AfterEach 用 JdbcTemplate 清理本用例数据并清 Redis key。
 */
class PurchaseConcurrentReturnIT extends ErpBaseIT {

    private long supplierId;
    private long warehouseId;
    private long productId;
    private long orderId;
    private final List<Long> returnIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (Long id : returnIds) {
            try {
                jdbcTemplate.update("DELETE FROM pur_return_item WHERE return_id = ?", id);
                jdbcTemplate.update("DELETE FROM pur_return WHERE id = ?", id);
            } catch (RuntimeException ignored) {
                // 清理容错
            }
        }
        if (orderId > 0) {
            jdbcTemplate.update("DELETE FROM pur_order_item WHERE order_id = ?", orderId);
            jdbcTemplate.update("DELETE FROM pur_order WHERE id = ?", orderId);
        }
        if (warehouseId > 0) {
            jdbcTemplate.update("DELETE FROM inv_flow WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM inv_stock WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM bas_warehouse WHERE id = ?", warehouseId);
        }
        if (productId > 0) {
            jdbcTemplate.update("DELETE FROM bas_product WHERE id = ?", productId);
            redisService.deleteQuietly(CacheKeys.stockDetail(productId));
        }
        if (supplierId > 0) {
            jdbcTemplate.update("DELETE FROM bas_supplier WHERE id = ?", supplierId);
        }
        if (warehouseId > 0 && productId > 0) {
            redisService.deleteQuietly(CacheKeys.stock(warehouseId, productId));
        }
        redisService.deleteQuietly(CacheKeys.warehouses(), CacheKeys.categories());
    }

    private Map<String, Object> returnBody(long sourceId, String qty) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sourceOrderId", sourceId);
        m.put("returnDate", LocalDate.now().toString());
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal(qty));
        it.put("price", new BigDecimal("10"));
        m.put("items", List.of(it));
        return m;
    }

    @Test
    void concurrentReturnAuditAllowsOnlyOneWhenTotalExceedsOriginal() throws Exception {
        String token = admin();
        supplierId = createSupplier(token, uniq("CRSUP"), "并发退货供应商");
        warehouseId = createWarehouse(token, uniq("CRWH"), "并发退货仓");
        productId = createProduct(token, uniq("CRSKU"), "并发退货商品", "10", "15", "0", "0");

        // 采购入库 10 件 @ 10 并审核（独立事务提交）
        Map<String, Object> po = new LinkedHashMap<>();
        po.put("supplierId", supplierId);
        po.put("warehouseId", warehouseId);
        po.put("orderDate", LocalDate.now().toString());
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal("10"));
        it.put("price", new BigDecimal("10"));
        po.put("items", List.of(it));
        orderId = postOk(token, "/api/purchase/orders", po).asLong();
        postOk(token, "/api/purchase/orders/" + orderId + "/audit", "");
        assertThat(stockQty(warehouseId, productId)).isEqualByComparingTo("10");

        // 两张各退 6 件的草稿（各自创建时已生效退货数为 0，均通过；6+6=12 > 10）
        returnIds.add(postOk(token, "/api/purchase/returns", returnBody(orderId, "6")).asLong());
        returnIds.add(postOk(token, "/api/purchase/returns", returnBody(orderId, "6")).asLong());

        int threads = returnIds.size();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger overQty = new AtomicInteger();
        AtomicInteger other = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final long retId = returnIds.get(i);
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    // 不同 id 的 @RepeatSubmit 摘要不同，无需清理
                    MvcResult r = mockMvc.perform(post("/api/purchase/returns/" + retId + "/audit")
                            .header("Authorization", bearer(token))).andReturn();
                    int status = r.getResponse().getStatus();
                    if (status == 200) {
                        success.incrementAndGet();
                    } else if (status == 400 && r.getResponse().getContentAsString().contains("可退")) {
                        overQty.incrementAndGet();
                    } else {
                        other.incrementAndGet();
                    }
                } catch (Exception e) {
                    other.incrementAndGet();
                }
            }));
        }
        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        go.countDown();
        for (Future<?> f : futures) {
            f.get(60, TimeUnit.SECONDS);
        }
        pool.shutdownNow();

        assertThat(other.get()).as("非预期结果").isZero();
        assertThat(success.get()).isEqualTo(1);
        assertThat(overQty.get()).isEqualTo(1);
        // 库存 10 − 6 = 4；流水：采购入库 1 条 + 采购退货出库 1 条
        assertThat(stockQty(warehouseId, productId)).isEqualByComparingTo("4");
        Integer outFlows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE warehouse_id = ? AND "
                + "product_id = ? AND biz_type = 2 AND direction = -1", Integer.class, warehouseId, productId);
        assertThat(outFlows).isEqualTo(1);
        BigDecimal sum = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(CASE WHEN direction=1 THEN quantity ELSE -quantity END),0) FROM inv_flow "
                        + "WHERE warehouse_id=? AND product_id=?", BigDecimal.class, warehouseId, productId);
        assertThat(sum).isEqualByComparingTo("4");
        // 一张已生效、一张仍为草稿
        int effective = 0;
        int draft = 0;
        for (Long id : returnIds) {
            Integer st = jdbcTemplate.queryForObject("SELECT status FROM pur_return WHERE id = ?", Integer.class, id);
            if (st != null && st == 1) {
                effective++;
            } else if (st != null && st == 0) {
                draft++;
            }
        }
        assertThat(effective).isEqualTo(1);
        assertThat(draft).isEqualTo(1);
    }
}
