package com.lighterp.module.inventory;

import com.lighterp.common.BizException;
import com.lighterp.common.enums.BizType;
import com.lighterp.common.exception.InsufficientStockException;
import com.lighterp.module.inventory.entity.InvFlow;
import com.lighterp.module.inventory.entity.InvStock;
import com.lighterp.module.inventory.mapper.InvFlowMapper;
import com.lighterp.module.inventory.mapper.InvStockMapper;
import com.lighterp.module.inventory.service.StockChangeResult;
import com.lighterp.module.inventory.service.StockCommand;
import com.lighterp.module.inventory.service.StockService;
import com.lighterp.support.BaseIntegrationTest;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 库存服务集成测试（事务回滚，不影响测试库数据）。
 */
@Transactional
class StockServiceIT extends BaseIntegrationTest {

    private static final long WH = 9001L;
    private static final long PID = 9001L;

    @Autowired
    StockService stockService;
    @Autowired
    InvStockMapper stockMapper;
    @Autowired
    InvFlowMapper flowMapper;

    private StockCommand in(String qty, String price) {
        return new StockCommand(WH, PID, new BigDecimal(qty), price == null ? null : new BigDecimal(price),
                BizType.PURCHASE_IN, 1L, "CG-TEST-1", LocalDate.of(2026, 12, 1), "采购入库");
    }

    private StockCommand out(String qty) {
        return new StockCommand(WH, PID, new BigDecimal(qty), null, BizType.SALES_OUT, 2L, "XS-TEST-1",
                LocalDate.of(2026, 12, 2), "销售出库");
    }

    private InvStock stock() {
        return stockMapper.selectOne(new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getWarehouseId, WH).eq(InvStock::getProductId, PID));
    }

    private List<InvFlow> flows() {
        return flowMapper.selectList(new LambdaQueryWrapper<InvFlow>()
                .eq(InvFlow::getWarehouseId, WH).eq(InvFlow::getProductId, PID).orderByAsc(InvFlow::getId));
    }

    @Test
    void firstInboundCreatesStockAndFlow() {
        StockChangeResult r = stockService.stockIn(in("10", "10"));
        assertThat(r.beforeQty()).isEqualByComparingTo("0");
        assertThat(r.afterQty()).isEqualByComparingTo("10");
        assertThat(r.price()).isEqualByComparingTo("10.0000");
        assertThat(r.amount()).isEqualByComparingTo("100.00");
        assertThat(r.avgCostAfter()).isEqualByComparingTo("10.0000");

        InvStock s = stock();
        assertThat(s.getQuantity()).isEqualByComparingTo("10.000");
        assertThat(s.getAvgCost()).isEqualByComparingTo("10.0000");

        List<InvFlow> fs = flows();
        assertThat(fs).hasSize(1);
        InvFlow f = fs.get(0);
        assertThat(f.getBizType()).isEqualTo(BizType.PURCHASE_IN.getCode());
        assertThat(f.getBizId()).isEqualTo(1L);
        assertThat(f.getBizNo()).isEqualTo("CG-TEST-1");
        assertThat(f.getBizDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(f.getDirection()).isEqualTo(1);
        assertThat(f.getQuantity()).isEqualByComparingTo("10");
        assertThat(f.getPrice()).isEqualByComparingTo("10");
        assertThat(f.getAmount()).isEqualByComparingTo("100.00");
        assertThat(f.getBeforeQty()).isEqualByComparingTo("0");
        assertThat(f.getAfterQty()).isEqualByComparingTo("10");
        assertThat(f.getOperName()).isNotBlank();
        assertThat(f.getOperTime()).isNotNull();
        assertThat(f.getRemark()).isEqualTo("采购入库");
    }

    @Test
    void secondInboundDifferentPriceRecomputesAverage() {
        stockService.stockIn(in("10", "10"));
        StockChangeResult r = stockService.stockIn(in("10", "12"));
        assertThat(r.avgCostAfter()).isEqualByComparingTo("11.0000");
        assertThat(r.amount()).isEqualByComparingTo("120.00");
        InvStock s = stock();
        assertThat(s.getQuantity()).isEqualByComparingTo("20");
        assertThat(s.getAvgCost()).isEqualByComparingTo("11.0000");
        assertThat(flows()).hasSize(2);
    }

    @Test
    void outboundUsesAverageCostAndKeepsAverage() {
        stockService.stockIn(in("10", "10"));
        stockService.stockIn(in("10", "12"));
        StockChangeResult r = stockService.stockOut(out("5"));
        assertThat(r.price()).isEqualByComparingTo("11.0000");
        assertThat(r.amount()).isEqualByComparingTo("55.00");
        assertThat(r.beforeQty()).isEqualByComparingTo("20");
        assertThat(r.afterQty()).isEqualByComparingTo("15");
        assertThat(r.avgCostAfter()).isEqualByComparingTo("11.0000");
        InvStock s = stock();
        assertThat(s.getQuantity()).isEqualByComparingTo("15");
        assertThat(s.getAvgCost()).isEqualByComparingTo("11.0000");
        InvFlow last = flows().get(flows().size() - 1);
        assertThat(last.getDirection()).isEqualTo(-1);
        assertThat(last.getPrice()).isEqualByComparingTo("11.0000");
        assertThat(last.getAmount()).isEqualByComparingTo("55.00");
    }

    @Test
    void outboundInsufficientStockThrowsAndLeavesDataUnchanged() {
        stockService.stockIn(in("3", "10"));
        assertThatThrownBy(() -> stockService.stockOut(out("5")))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("库存不足")
                .hasMessageContaining("当前 3")
                .hasMessageContaining("需要 5");
        InvStock s = stock();
        assertThat(s.getQuantity()).isEqualByComparingTo("3");
        assertThat(flows()).hasSize(1);
    }

    @Test
    void outboundOnMissingStockRowThrowsInsufficient() {
        assertThatThrownBy(() -> stockService.stockOut(out("1")))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void autoPriceUsesCurrentAverageWhenPriceNull() {
        stockService.stockIn(in("10", "10"));
        StockChangeResult r = stockService.stockIn(in("10", null));
        assertThat(r.price()).isEqualByComparingTo("10.0000");
        assertThat(r.avgCostAfter()).isEqualByComparingTo("10.0000");
    }

    @Test
    void negativeOrZeroQuantityRejected() {
        assertThatThrownBy(() -> stockService.stockIn(in("0", "10"))).isInstanceOf(BizException.class);
        assertThatThrownBy(() -> stockService.stockIn(in("-1", "10"))).isInstanceOf(BizException.class);
        assertThatThrownBy(() -> stockService.stockOut(out("0"))).isInstanceOf(BizException.class);
    }

    @Test
    void negativePriceRejected() {
        assertThatThrownBy(() -> stockService.stockIn(in("1", "-2"))).isInstanceOf(BizException.class);
    }

    @Test
    void getForUpdateReturnsCurrentSnapshot() {
        stockService.stockIn(in("4", "7.5"));
        StockService.StockSnapshot snap = stockService.getForUpdate(WH, PID);
        assertThat(snap.quantity()).isEqualByComparingTo("4");
        assertThat(snap.avgCost()).isEqualByComparingTo("7.5000");
    }
}
