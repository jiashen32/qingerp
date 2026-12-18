package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 销售/采购报表分组行：净额（出库/入库 − 退货）。
 */
@Getter
@Setter
public class NamedAmountVO {

    /** 分组名：商品名 / 客户名 / 供应商名 / 业务员昵称 / 日期 yyyy-MM-dd */
    private String name;
    private BigDecimal qty;
    private BigDecimal amount;
    /** 单据数（仅统计出库/入库单，退货不计） */
    private Integer orderCount;
}
