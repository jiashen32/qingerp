package com.lighterp.module.purchase.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采购入库单列表项。
 */
@Getter
@Setter
public class PurOrderVO {

    private Long id;
    private String orderNo;
    private Long supplierId;
    private String supplierName;
    private Long warehouseId;
    private String warehouseName;
    private LocalDate orderDate;
    private Long handlerId;
    private String handlerName;
    private BigDecimal totalQty;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private Integer status;
    private String statusName;
    private String remark;
    private Long auditBy;
    private LocalDateTime auditTime;
    private Long createBy;
    private String createByName;
    private LocalDateTime createTime;
}
