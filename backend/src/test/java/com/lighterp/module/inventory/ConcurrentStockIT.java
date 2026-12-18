package com.lighterp.module.inventory;

import com.lighterp.common.CacheKeys;
import com.lighterp.common.enums.BizType;
import com.lighterp.common.exception.InsufficientStockException;
import com.lighterp.module.inventory.entity.InvFlow;
import com.lighterp.module.inventory.entity.InvStock;
import com.lighterp.module.inventory.mapper.InvFlowMapper;
import com.lighterp.module.inventory.mapper.InvStockMapper;
import com.lighterp.module.inventory.service.StockCommand;
import com.lighterp.module.inventory.service.StockService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lighterp.support.BaseIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 并发库存测试：多线程同时出库/入库同一 (仓库, 商品)，验证不超卖、流水与库存一致。
 * 注意：本类不加 @Transactional（需要真实提交以触发行锁竞争），@AfterEach 清理数据。
 */
class ConcurrentStockIT extends BaseIntegrationTest {

    private static final long WH = 9101L;
    private static final long PID = 9101L;

    @Autowired
    StockService stockService;
    @Autowired
    InvStockMapper stockMapper;
    @Autowired
    InvFlowMapper flowMapper;
    @Autowired
    TransactionTemplate txTemplate;
    @Autowired
    JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setup() {
        cleanup();
        // 初始入库 10 件（独立事务提交）
        txTemplate.executeWithoutResult(s -> stockService.stockIn(new StockCommand(WH, PID, new BigDecimal("10"),
                new BigDecimal("10.0000"), BizType.PURCHASE_IN, 1L, "CG-INIT", LocalDate.now(), "初始化")));
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM inv_flow WHERE warehouse_id = ? AND product_id = ?", WH, PID);
        jdbcTemplate.update("DELETE FROM inv_stock WHERE warehouse_id = ? AND product_id = ?", WH, PID);
        redisService.deleteQuietly(CacheKeys.stock(WH, PID), CacheKeys.stockDetail(PID));
    }

    private InvStock stock() {
        return stockMapper.selectOne(new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getWarehouseId, WH).eq(InvStock::getProductId, PID));
    }

    private List<InvFlow> flows() {
        return flowMapper.selectList(new LambdaQueryWrapper<InvFlow>()
                .eq(InvFlow::getWarehouseId, WH).eq(InvFlow::getProductId, PID));
    }

    @Test
    void concurrentOutboundNeverOversells() throws Exception {
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger insufficient = new AtomicInteger();
        AtomicInteger other = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    txTemplate.executeWithoutResult(s -> stockService.stockOut(new StockCommand(WH, PID,
                            new BigDecimal("3"), null, BizType.SALES_OUT, 100L + idx, "XS-C-" + idx,
                            LocalDate.now(), "并发出库")));
                    success.incrementAndGet();
                } catch (InsufficientStockException e) {
                    insufficient.incrementAndGet();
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

        assertThat(other.get()).as("非库存不足异常").isZero();
        assertThat(success.get()).isEqualTo(3);
        assertThat(insufficient.get()).isEqualTo(5);
        InvStock s = stock();
        assertThat(s.getQuantity()).isEqualByComparingTo("1");
        List<InvFlow> outFlows = flows().stream().filter(f -> f.getDirection() == -1).toList();
        assertThat(outFlows).hasSize(3);
        BigDecimal outSum = outFlows.stream().map(InvFlow::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(outSum).isEqualByComparingTo("9");
        assertThat(flows()).hasSize(4);
    }

    @Test
    void concurrentInboundNeverLosesUpdates() throws Exception {
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger other = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    txTemplate.executeWithoutResult(s -> stockService.stockIn(new StockCommand(WH, PID,
                            new BigDecimal("1"), new BigDecimal("12.0000"), BizType.PURCHASE_IN, 200L + idx,
                            "CG-C-" + idx, LocalDate.now(), "并发入库")));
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

        assertThat(other.get()).isZero();
        InvStock s = stock();
        assertThat(s.getQuantity()).isEqualByComparingTo("20");
        // 均价理论值 = (10*10 + 10*12)/20 = 11；按设计 §6.2 每步入库均价四舍五入 4 位后落库，
        // 10 次入库的累计舍入误差允许在 0.001 以内（实际迭代结果 10.9999）
        assertThat(s.getAvgCost()).isCloseTo(new BigDecimal("11.0000"), org.assertj.core.data.Offset.offset(new BigDecimal("0.001")));
        assertThat(flows()).hasSize(11);
    }
}
