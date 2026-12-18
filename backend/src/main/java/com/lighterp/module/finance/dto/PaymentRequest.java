package com.lighterp.module.finance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 收款/付款登记请求。
 */
@Getter
@Setter
public class PaymentRequest {

    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0.01", message = "金额必须大于 0")
    @Digits(integer = 14, fraction = 2, message = "金额最多 14 位整数、2 位小数")
    private BigDecimal amount;

    /** 收付款日期，空则取今天；不得晚于今天 */
    private LocalDate payDate;

    /** 方式 1现金 2银行转账 3微信 4支付宝 5其他 */
    private Integer method;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;
}
