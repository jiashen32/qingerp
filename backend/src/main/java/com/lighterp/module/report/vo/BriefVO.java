package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 小程序经营简报（老板/管理员）：今日、本月、库存、预警、7 日趋势与 Top3。
 */
@Getter
@Setter
public class BriefVO {

    private BigDecimal todaySales;
    private BigDecimal todayPurchase;
    private BigDecimal monthSales;
    private BigDecimal monthPurchase;
    private BigDecimal monthProfit;
    private BigDecimal stockValue;
    private Long warningCount;
    private BigDecimal receivableTotal;
    private BigDecimal payableTotal;
    private List<WeekTrendVO> weekTrend = new ArrayList<>();
    private List<DashboardTopVO> topProducts = new ArrayList<>();
}
