package com.lighterp.module.purchase.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 采购入库单保存请求（新增/修改草稿）。
 */
@Getter
@Setter
public class PurOrderSaveRequest {

    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    @NotNull(message = "入库仓库不能为空")
    private Long warehouseId;

    /** 业务日期，空则取今天；不得晚于今天 */
    private LocalDate orderDate;

    /** 经办人，空则取当前用户 */
    private Long handlerId;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;

    @Valid
    @NotEmpty(message = "采购明细不能为空")
    private List<Item> items;

    @Getter
    @Setter
    public static class Item {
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
}
