package com.lighterp.module.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@TableName("inv_flow")
public class InvFlow {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long warehouseId;
    private Long productId;
    private Integer bizType;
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
