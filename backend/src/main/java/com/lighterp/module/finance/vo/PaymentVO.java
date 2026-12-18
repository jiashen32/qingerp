package com.lighterp.module.finance.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class PaymentVO {

    private Long id;
    private String paymentNo;
    private Integer type;
    private String typeName;
    private Long sourceOrderId;
    private String sourceOrderNo;
    private Long partnerId;
    private String partnerName;
    private BigDecimal amount;
    private LocalDate payDate;
    private Integer method;
    private String methodName;
    private String remark;
    private Long createBy;
    private String createByName;
    private LocalDateTime createTime;
}
