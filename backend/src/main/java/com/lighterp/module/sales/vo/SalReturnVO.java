package com.lighterp.module.sales.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 销售退货单列表项。
 */
@Getter
@Setter
public class SalReturnVO {

    private Long id;
    private String returnNo;
    private Long sourceOrderId;
    private String sourceOrderNo;
    private Long customerId;
    private String customerName;
    private Long warehouseId;
    private String warehouseName;
    private LocalDate returnDate;
    private Long salespersonId;
    private String salespersonName;
    private BigDecimal totalQty;
    private BigDecimal totalAmount;
    private Integer status;
    private String statusName;
    private String remark;
    private Long auditBy;
    private LocalDateTime auditTime;
    private Long createBy;
    private String createByName;
    private LocalDateTime createTime;
}
