package com.lighterp.module.sales.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 销售退货单主表（sal_return）。
 */
@Getter
@Setter
@TableName("sal_return")
public class SalReturn {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String returnNo;
    private Long sourceOrderId;
    private Long customerId;
    private Long warehouseId;
    private LocalDate returnDate;
    private Long salespersonId;
    private BigDecimal totalQty;
    private BigDecimal totalAmount;
    private Integer status;
    private String remark;
    private Long auditBy;
    private LocalDateTime auditTime;
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
