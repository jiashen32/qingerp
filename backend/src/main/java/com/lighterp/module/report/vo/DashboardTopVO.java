package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 看板销售 Top 商品项。
 */
@Getter
@Setter
public class DashboardTopVO {

    private String productName;
    private BigDecimal qty;
    private BigDecimal amount;
}
