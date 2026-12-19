package com.lighterp.module.miniapp.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 小程序单据明细行请求。
 */
@Getter
@Setter
public class MiniItemRequest {

    @NotNull(message = "商品不能为空")
    private Long productId;

    @NotNull(message = "数量不能为空")
    @DecimalMin(value = "0.001", message = "数量必须大于 0")
    @Digits(integer = 11, fraction = 3, message = "数量最多 11 位整数、3 位小数")
    private BigDecimal qty;

    @NotNull(message = "单价不能为空")
    @DecimalMin(value = "0", message = "单价不能为负数")
    @Digits(integer = 10, fraction = 4, message = "单价最多 10 位整数、4 位小数")
    private BigDecimal price;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;
}
