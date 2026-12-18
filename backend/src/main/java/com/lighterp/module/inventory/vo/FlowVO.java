package com.lighterp.module.inventory.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class FlowVO {

    private Long id;
    private Long warehouseId;
    private String warehouseName;
    private Long productId;
    private String productName;
    private String spec;
    private String unit;
    private Integer bizType;
    private String bizTypeName;
    private Long bizId;
    private String bizNo;
    private LocalDate bizDate;
    private Integer direction;
    private BigDecimal quantity;
    private BigDecimal price;
    private BigDecimal amount;
    private BigDecimal beforeQty;
    private BigDecimal afterQty;
    private Long operId;
    private String operName;
    private LocalDateTime operTime;
    private String remark;
}
