package com.lighterp.module.inventory.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class WarningVO {

    private Long warehouseId;
    private String warehouseName;
    private Long productId;
    private String skuNo;
    private String productName;
    private String spec;
    private String unit;
    private BigDecimal quantity;
    private BigDecimal minStock;
    private BigDecimal maxStock;
    /** low 缺货 / high 积压 */
    private String type;
    /** 缺货：minStock − quantity；积压：quantity − maxStock */
    private BigDecimal suggestQty;
}
