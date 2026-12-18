package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 经营看板数据。
 */
@Getter
@Setter
public class DashboardVO {

    private BigDecimal todaySales;
    private BigDecimal todayPurchase;
    private BigDecimal monthSales;
    private BigDecimal monthPurchase;
    private BigDecimal monthProfit;
    private BigDecimal stockValue;
    private Long warningCount;
    private BigDecimal receivableTotal;
    private BigDecimal payableTotal;
    private List<DashboardTrendVO> trend = new ArrayList<>();
    private List<DashboardTopVO> topProducts = new ArrayList<>();
    private List<RecentOrderVO> recentOrders = new ArrayList<>();
}
