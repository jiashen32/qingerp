package com.lighterp.module.purchase.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采购退货单列表项。
 */
@Getter
@Setter
public class PurReturnVO {

    private Long id;
    private String returnNo;
    private Long sourceOrderId;
    private String sourceOrderNo;
    private Long supplierId;
    private String supplierName;
    private Long warehouseId;
    private String warehouseName;
    private LocalDate returnDate;
    private Long handlerId;
    private String handlerName;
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
