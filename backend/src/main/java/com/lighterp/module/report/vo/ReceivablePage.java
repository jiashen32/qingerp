package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 应收/应付汇总列表 + 余额合计。
 */
@Getter
@Setter
public class ReceivablePage {

    private List<ReceivableVO> list = new ArrayList<>();
    private BigDecimal totalBalance = BigDecimal.ZERO.setScale(2);
}
