package com.lighterp.module.purchase.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 采购退货单详情。
 */
@Getter
@Setter
public class PurReturnDetailVO extends PurReturnVO {

    private List<Item> items = new ArrayList<>();

    @Getter
    @Setter
    public static class Item {
        private Long id;
        private Long sourceItemId;
        private Long productId;
        private String skuNo;
        private String productName;
        private String spec;
        private String unit;
        private BigDecimal qty;
        private BigDecimal price;
        private BigDecimal amount;
        private BigDecimal costPrice;
        private BigDecimal costAmount;
    }
}
