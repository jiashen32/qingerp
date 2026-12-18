package com.lighterp.module.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
public class CheckItemsRequest {

    @Valid
    @NotEmpty(message = "请提交盘点明细")
    private List<Item> items;

    @Getter
    @Setter
    public static class Item {
        @NotNull(message = "明细ID不能为空")
        private Long id;

        /** 实盘数量，null 表示未盘 */
        @DecimalMin(value = "0", message = "实盘数量不能为负数")
        @Digits(integer = 11, fraction = 3, message = "实盘数量最多 11 位整数、3 位小数")
        private BigDecimal actualQty;
    }
}
