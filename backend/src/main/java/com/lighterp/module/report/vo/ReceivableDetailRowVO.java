package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 应收/应付明细行：期初 → 单据（正行）→ 退货（负行）→ 收付款（负行），balance 为累计余额。
 */
@Getter
@Setter
public class ReceivableDetailRowVO {

    private LocalDate date;
    /** 期初 / 销售出库 / 销售退货 / 收款 / 采购入库 / 采购退货 / 付款 */
    private String type;
    private String no;
    /** 带符号：单据为正，退货/收付款为负 */
    private BigDecimal amount;
    /** 该单已收/已付金额（收付款行取本行金额） */
    private BigDecimal settled;
    /** 累计余额 */
    private BigDecimal balance;
}
