package com.lighterp.module.inventory.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 库存成本计算纯函数（移动加权平均法，设计 §6.2）。
 * 数量 3 位小数、单价 4 位小数、金额 2 位小数，全部 HALF_UP。
 */
public final class StockCalculator {

    private StockCalculator() {
    }

    /**
     * 入库后的移动加权平均成本。
     * newQty = oldQty + inQty；newQty == 0 保持原均价；否则 (oldAvgCost * oldQty + inAmount) / newQty，4 位 HALF_UP。
     */
    public static BigDecimal inboundAvg(BigDecimal oldQty, BigDecimal oldAvgCost, BigDecimal inQty, BigDecimal inAmount) {
        BigDecimal q = oldQty == null ? BigDecimal.ZERO : oldQty;
        BigDecimal avg = oldAvgCost == null ? BigDecimal.ZERO : oldAvgCost;
        BigDecimal iq = inQty == null ? BigDecimal.ZERO : inQty;
        BigDecimal ia = inAmount == null ? BigDecimal.ZERO : inAmount;
        BigDecimal newQty = q.add(iq);
        if (newQty.signum() == 0) {
            return avg.setScale(4, RoundingMode.HALF_UP);
        }
        return avg.multiply(q).add(ia).divide(newQty, 4, RoundingMode.HALF_UP);
    }

    /** 行金额 = qty × price，2 位 HALF_UP */
    public static BigDecimal lineAmount(BigDecimal qty, BigDecimal price) {
        BigDecimal q = qty == null ? BigDecimal.ZERO : qty;
        BigDecimal p = price == null ? BigDecimal.ZERO : price;
        return q.multiply(p).setScale(2, RoundingMode.HALF_UP);
    }

    /** 出库成本金额 = qty × avgCost，2 位 HALF_UP */
    public static BigDecimal outboundCost(BigDecimal qty, BigDecimal avgCost) {
        return lineAmount(qty, avgCost);
    }
}
