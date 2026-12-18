package com.lighterp.module.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
public class AdjustSaveRequest {

    @NotNull(message = "仓库不能为空")
    private Long warehouseId;

    @NotNull(message = "调整类型不能为空")
    private Integer adjustType;

    @Size(max = 255, message = "调整原因长度不能超过 255")
    private String reason;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;

    @Valid
    @NotEmpty(message = "调整明细不能为空")
    private List<Item> items;

    @Getter
    @Setter
    public static class Item {
        @NotNull(message = "商品不能为空")
        private Long productId;

        @NotNull(message = "调整数量不能为空")
        @Digits(integer = 11, fraction = 3, message = "调整数量最多 11 位整数、3 位小数")
        private BigDecimal qty;

        @DecimalMin(value = "0", message = "成本单价不能为负数")
        @Digits(integer = 10, fraction = 4, message = "成本单价最多 10 位整数、4 位小数")
        private BigDecimal price;
    }
}
