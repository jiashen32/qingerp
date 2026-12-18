package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 小程序经营简报 7 日销售趋势项。
 */
@Getter
@Setter
public class WeekTrendVO {

    private LocalDate date;
    private BigDecimal salesAmount;
}
