package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 应收/应付汇总行（按往来单位）。
 */
@Getter
@Setter
public class ReceivableVO {

    private Long partnerId;
    private String code;
    private String name;
    private BigDecimal initAmount;
    private BigDecimal orderAmount;
    private BigDecimal returnAmount;
    private BigDecimal settledAmount;
    /** 余额 = 期初 + 单据 − 退货 − 已收/已付（可为负） */
    private BigDecimal balance;
}
