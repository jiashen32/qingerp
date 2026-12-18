package com.lighterp.module.basic.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class ProductSaveRequest {

    @NotBlank(message = "商品编码不能为空")
    @Size(max = 50, message = "商品编码长度不能超过 50")
    private String skuNo;

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 100, message = "商品名称长度不能超过 100")
    private String name;

    private Long categoryId;

    @Size(max = 100, message = "规格长度不能超过 100")
    private String spec;

    @Size(max = 20, message = "单位长度不能超过 20")
    private String unit;

    @Size(max = 64, message = "条码长度不能超过 64")
    private String barcode;

    @NotNull(message = "参考进价不能为空")
    @DecimalMin(value = "0", message = "参考进价不能为负数")
    @Digits(integer = 10, fraction = 4, message = "参考进价最多 10 位整数、4 位小数")
    private BigDecimal purchasePrice;

    @NotNull(message = "参考售价不能为空")
    @DecimalMin(value = "0", message = "参考售价不能为负数")
    @Digits(integer = 10, fraction = 4, message = "参考售价最多 10 位整数、4 位小数")
    private BigDecimal salePrice;

    @NotNull(message = "库存下限不能为空")
    @DecimalMin(value = "0", message = "库存下限不能为负数")
    @Digits(integer = 11, fraction = 3, message = "库存下限最多 11 位整数、3 位小数")
    private BigDecimal minStock;

    @NotNull(message = "库存上限不能为空")
    @DecimalMin(value = "0", message = "库存上限不能为负数")
    @Digits(integer = 11, fraction = 3, message = "库存上限最多 11 位整数、3 位小数")
    private BigDecimal maxStock;

    @Size(max = 255, message = "图片地址长度不能超过 255")
    private String image;

    private Integer status;
    private String remark;
}
