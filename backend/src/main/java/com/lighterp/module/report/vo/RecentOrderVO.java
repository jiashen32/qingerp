package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 看板最近单据项（采购入库 / 销售出库合并，含草稿）。
 */
@Getter
@Setter
public class RecentOrderVO {

    /** purchase / sales */
    private String type;
    private Long id;
    private String no;
    private String partnerName;
    private BigDecimal amount;
    private Integer status;
    private LocalDateTime createTime;
}
