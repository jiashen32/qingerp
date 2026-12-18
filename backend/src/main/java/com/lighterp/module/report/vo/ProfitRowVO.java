package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 毛利报表行：净销售额、净成本、毛利、毛利率（分母 0 时为 null）。
 */
@Getter
@Setter
public class ProfitRowVO {

    private String name;
    private BigDecimal qty;
    private BigDecimal salesAmount;
    private BigDecimal costAmount;
    private BigDecimal profit;
    /** 百分比，保留 1 位；销售额为 0 时为 null */
    private BigDecimal profitRate;
}
