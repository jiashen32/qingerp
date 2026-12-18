package com.lighterp.module.sales.dto;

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
 * 销售退货单保存请求。仓库/客户固定取原销售单，请求中不传。
 */
@Getter
@Setter
public class SalReturnSaveRequest {

    @NotNull(message = "原销售单不能为空")
    private Long sourceOrderId;

    /** 退货日期，空则取今天；不得晚于今天 */
    private LocalDate returnDate;

    private Long salespersonId;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;

    @Valid
    @NotEmpty(message = "退货明细不能为空")
    private List<Item> items;

    @Getter
    @Setter
    public static class Item {
        /** 原销售单明细 ID（可空：按商品匹配原明细） */
        private Long sourceItemId;

        @NotNull(message = "商品不能为空")
        private Long productId;

        @NotNull(message = "退货数量不能为空")
        @DecimalMin(value = "0.001", message = "退货数量必须大于 0")
        @Digits(integer = 11, fraction = 3, message = "退货数量最多 11 位整数、3 位小数")
        private BigDecimal qty;

        @NotNull(message = "退货单价不能为空")
        @DecimalMin(value = "0", message = "退货单价不能为负数")
        @Digits(integer = 10, fraction = 4, message = "退货单价最多 10 位整数、4 位小数")
        private BigDecimal price;
    }
}
