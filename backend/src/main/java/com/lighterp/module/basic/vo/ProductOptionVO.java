package com.lighterp.module.basic.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 商品下拉选项（仅启用商品）。
 */
@Getter
@Setter
public class ProductOptionVO {

    private Long id;
    private String skuNo;
    private String name;
    private String spec;
    private String unit;
    private String barcode;
    private BigDecimal purchasePrice;
    private BigDecimal salePrice;
    private String image;
}
