package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 进销存汇总行（按 仓库 × 商品）：期初、本期入库、本期出库、期末。
 */
@Getter
@Setter
public class StockSummaryVO {

    private Long warehouseId;
    private String warehouseName;
    private Long productId;
    private String productName;
    private String spec;
    private String unit;
    private BigDecimal beginQty;
    private BigDecimal beginAmount;
    private BigDecimal inQty;
    private BigDecimal inAmount;
    private BigDecimal outQty;
    private BigDecimal outAmount;
    private BigDecimal endQty;
    private BigDecimal endAmount;
}
