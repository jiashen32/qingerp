package com.lighterp.module.basic.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class CustomerSaveRequest {

    @NotBlank(message = "客户编码不能为空")
    @Size(max = 50, message = "客户编码长度不能超过 50")
    private String code;

    @NotBlank(message = "客户名称不能为空")
    @Size(max = 100, message = "客户名称长度不能超过 100")
    private String name;

    @Size(max = 50, message = "联系人长度不能超过 50")
    private String contact;

    @Size(max = 20, message = "联系电话长度不能超过 20")
    private String phone;

    @Size(max = 255, message = "地址长度不能超过 255")
    private String address;

    @DecimalMin(value = "0", message = "信用额度不能为负数")
    @Digits(integer = 14, fraction = 2, message = "信用额度最多 14 位整数、2 位小数")
    private BigDecimal creditLimit;

    @DecimalMin(value = "0", message = "期初应收不能为负数")
    @Digits(integer = 14, fraction = 2, message = "期初应收最多 14 位整数、2 位小数")
    private BigDecimal initReceivable;

    private Integer status;
    private String remark;
}
