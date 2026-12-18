package com.lighterp.module.basic.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class ProductVO {

    private Long id;
    private String skuNo;
    private String name;
    private Long categoryId;
    private String categoryName;
    private String spec;
    private String unit;
    private String barcode;
    private BigDecimal purchasePrice;
    private BigDecimal salePrice;
    private BigDecimal minStock;
    private BigDecimal maxStock;
    private String image;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;
}
