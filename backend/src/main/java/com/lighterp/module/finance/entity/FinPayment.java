package com.lighterp.module.finance.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@TableName("fin_payment")
public class FinPayment {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String paymentNo;
    /** 1 收款 / 2 付款 */
    private Integer type;
    private Long sourceOrderId;
    private String sourceOrderNo;
    private Long partnerId;
    private String partnerName;
    private BigDecimal amount;
    private LocalDate payDate;
    private Integer method;
    private String remark;
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
