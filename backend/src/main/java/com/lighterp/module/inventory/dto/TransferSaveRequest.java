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
public class TransferSaveRequest {

    @NotNull(message = "调出仓库不能为空")
    private Long fromWarehouseId;

    @NotNull(message = "调入仓库不能为空")
    private Long toWarehouseId;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;

    @Valid
    @NotEmpty(message = "调拨明细不能为空")
    private List<Item> items;

    @Getter
    @Setter
    public static class Item {
        @NotNull(message = "商品不能为空")
        private Long productId;

        @NotNull(message = "调拨数量不能为空")
        @DecimalMin(value = "0.001", message = "调拨数量必须大于 0")
        @Digits(integer = 11, fraction = 3, message = "调拨数量最多 11 位整数、3 位小数")
        private BigDecimal qty;
    }
}
