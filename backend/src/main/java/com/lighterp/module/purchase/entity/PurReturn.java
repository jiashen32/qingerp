package com.lighterp.module.purchase.entity;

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
 * 采购退货单主表（pur_return）。
 */
@Getter
@Setter
@TableName("pur_return")
public class PurReturn {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String returnNo;
    private Long sourceOrderId;
    private Long supplierId;
    private Long warehouseId;
    private LocalDate returnDate;
    private Long handlerId;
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
