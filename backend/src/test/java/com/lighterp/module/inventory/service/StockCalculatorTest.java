package com.lighterp.module.inventory.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class StockCalculatorTest {

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    @Test
    void inboundAvgWeightedAverage() {
        // (10*10 + 10*12) / 20 = 11
        assertThat(StockCalculator.inboundAvg(d("10"), d("10"), d("10"), d("120"))).isEqualTo(d("11.0000"));
    }

    @Test
    void inboundAvgFromEmpty() {
        assertThat(StockCalculator.inboundAvg(d("0"), d("0"), d("5"), d("50"))).isEqualTo(d("10.0000"));
    }

    @Test
    void inboundAvgRoundsHalfUp4() {
        // (3*10.5 + 12.3456) / 4 = 10.9614
        assertThat(StockCalculator.inboundAvg(d("3"), d("10.5000"), d("1"), d("12.3456"))).isEqualTo(d("10.9614"));
    }

    @Test
    void inboundAvgZeroQuantityKeepsAvg() {
        assertThat(StockCalculator.inboundAvg(d("5"), d("8"), d("0"), d("0"))).isEqualTo(d("8.0000"));
    }

    @Test
    void inboundAvgHandlesNulls() {
        assertThat(StockCalculator.inboundAvg(null, null, d("2"), d("20"))).isEqualTo(d("10.0000"));
        assertThat(StockCalculator.inboundAvg(d("0"), d("0"), d("0"), d("0"))).isEqualTo(d("0.0000"));
    }

    @Test
    void lineAmountRoundsHalfUp2() {
        assertThat(StockCalculator.lineAmount(d("3"), d("1.2345"))).isEqualTo(d("3.70"));
        assertThat(StockCalculator.lineAmount(d("10"), d("22.0"))).isEqualTo(d("220.00"));
    }

    @Test
    void outboundCostRoundsHalfUp2NotBankers() {
        // 1 * 0.3350 = 0.335 → HALF_UP → 0.34（银行家舍入会得 0.34 也是，但 0.345→0.35 可区分）
        assertThat(StockCalculator.outboundCost(d("1"), d("0.3350"))).isEqualTo(d("0.34"));
        assertThat(StockCalculator.outboundCost(d("1"), d("0.3450"))).isEqualTo(d("0.35"));
        assertThat(StockCalculator.outboundCost(d("3"), d("11.0000"))).isEqualTo(d("33.00"));
    }

    @Test
    void outboundCostHandlesNulls() {
        assertThat(StockCalculator.outboundCost(null, d("5"))).isEqualTo(d("0.00"));
        assertThat(StockCalculator.outboundCost(d("2"), null)).isEqualTo(d("0.00"));
    }
}
