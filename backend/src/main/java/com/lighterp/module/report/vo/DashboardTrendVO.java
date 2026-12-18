package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 看板 30 日趋势项。
 */
@Getter
@Setter
public class DashboardTrendVO {

    private LocalDate date;
    private BigDecimal salesAmount;
    private BigDecimal purchaseAmount;
}
