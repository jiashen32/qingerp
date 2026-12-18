package com.lighterp.module.purchase.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 可退明细项：原数量、已退数量、可退数量（草稿退货不计入已退）。
 */
@Getter
@Setter
public class ReturnableItemVO {

    private Long sourceItemId;
    private Long productId;
    private String skuNo;
    private String productName;
    private String spec;
    private String unit;
    private BigDecimal origQty;
    private BigDecimal returnedQty;
    private BigDecimal returnableQty;
    private BigDecimal price;
}
