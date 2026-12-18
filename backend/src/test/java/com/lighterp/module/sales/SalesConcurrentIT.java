package com.lighterp.module.sales;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.enums.BizType;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 并发超卖测试（非事务）：库存 5，3 张销售单各 2 件并发生效 → 2 张成功（库存剩 1），1 张失败（400 库存不足），流水与库存一致。
 * 注意：不加 @Transactional，需要真实提交以触发行锁竞争；@AfterEach 用 JdbcTemplate 清理本用例数据并清 Redis key。
 */
class SalesConcurrentIT extends ErpBaseIT {

    @Autowired
    private TransactionTemplate txTemplate;

    private long customerId;
    private long warehouseId;
    private long productId;
    private final List<Long> orderIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (Long id : orderIds) {
            try {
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
        if (productId > 0) {
            jdbcTemplate.update("DELETE FROM bas_product WHERE id = ?", productId);
            redisService.deleteQuietly(CacheKeys.stockDetail(productId));
        }
        if (customerId > 0) {
            jdbcTemplate.update("DELETE FROM bas_customer WHERE id = ?", customerId);
        }
        if (warehouseId > 0 && productId > 0) {
            redisService.deleteQuietly(CacheKeys.stock(warehouseId, productId));
        }
        // 清理基础资料缓存（仓库/分类缓存可能因造数被写入）
        redisService.deleteQuietly(CacheKeys.warehouses(), CacheKeys.categories());
    }

    @Test
    void concurrentAuditNeverOversells() throws Exception {
        String token = admin();
        customerId = createCustomer(token, uniq("SCCUS"), "并发客户");
        warehouseId = createWarehouse(token, uniq("SCWH"), "并发仓");
        productId = createProduct(token, uniq("SCSKU"), "并发商品", "10", "15", "0", "0");
        // 初始库存 5（独立事务提交）
        txTemplate.executeWithoutResult(s -> stockIn(warehouseId, productId, "5", "10"));

        // 3 张草稿销售单，各 2 件
        for (int i = 0; i < 3; i++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("customerId", customerId);
            m.put("warehouseId", warehouseId);
            m.put("orderDate", LocalDate.now().toString());
            Map<String, Object> it = new LinkedHashMap<>();
            it.put("productId", productId);
            it.put("qty", new BigDecimal("2"));
            it.put("price", new BigDecimal("15"));
            m.put("items", List.of(it));
            orderIds.add(postOk(token, "/api/sales/orders", m).asLong());
        }

        int threads = orderIds.size();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger insufficient = new AtomicInteger();
        AtomicInteger other = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final long orderId = orderIds.get(i);
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    clearRepeat();
                    MvcResult r = mockMvc.perform(post("/api/sales/orders/" + orderId + "/audit")
                            .header("Authorization", bearer(token))).andReturn();
                    int status = r.getResponse().getStatus();
                    if (status == 200) {
                        success.incrementAndGet();
                    } else if (status == 400 && r.getResponse().getContentAsString().contains("库存不足")) {
                        insufficient.incrementAndGet();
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
        assertThat(success.get()).isEqualTo(2);
        assertThat(insufficient.get()).isEqualTo(1);

        // 库存剩 1
        assertThat(stockQty(warehouseId, productId)).isEqualByComparingTo("1");
        // 流水：初始入库 1 条 + 成功出库 2 条；出库合计 4 = 5 − 1
        List<Map<String, Object>> flows = jdbcTemplate.queryForList(
                "SELECT biz_id, biz_type, direction, quantity, before_qty, after_qty FROM inv_flow "
                        + "WHERE warehouse_id = ? AND product_id = ? ORDER BY id", warehouseId, productId);
        assertThat(flows).hasSize(3);
        List<Map<String, Object>> outFlows = flows.stream().filter(f -> ((Number) f.get("direction")).intValue() == -1).toList();
        assertThat(outFlows).hasSize(2);
        BigDecimal outSum = BigDecimal.ZERO;
        for (Map<String, Object> f : outFlows) {
            assertThat(((Number) f.get("biz_type")).intValue()).isEqualTo(BizType.SALES_OUT.getCode());
            outSum = outSum.add((BigDecimal) f.get("quantity"));
        }
        assertThat(outSum).isEqualByComparingTo("4");
        // 流水净和 = 库存
        BigDecimal sum = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(CASE WHEN direction=1 THEN quantity ELSE -quantity END),0) FROM inv_flow "
                        + "WHERE warehouse_id=? AND product_id=?", BigDecimal.class, warehouseId, productId);
        assertThat(sum).isEqualByComparingTo("1");
        // 单据状态：2 张已生效，1 张仍为草稿
        int effective = 0;
        int draft = 0;
        for (Long id : orderIds) {
            Integer st = jdbcTemplate.queryForObject("SELECT status FROM sal_order WHERE id = ?", Integer.class, id);
            if (st != null && st == 1) {
                effective++;
            } else if (st != null && st == 0) {
                draft++;
            }
        }
        assertThat(effective).isEqualTo(2);
        assertThat(draft).isEqualTo(1);
        // 基于库存列表接口核对（缓存已被清理/回源）
        JsonNode detail = json(mockMvc.perform(authGet("/api/sales/orders/" + orderIds.get(0), token)).andReturn()).path("data");
        assertThat(detail.path("orderNo").asText()).startsWith("XS");
    }
}
