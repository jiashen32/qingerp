package com.lighterp.module.inventory.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class StockItemVO {

    private Long id;
    private Long warehouseId;
    private String warehouseName;
    private Long productId;
    private String skuNo;
    private String productName;
    private String spec;
    private String unit;
    private String barcode;
    private BigDecimal quantity;
    private BigDecimal avgCost;
    /** quantity × avgCost，2 位 */
    private BigDecimal stockValue;
    private BigDecimal minStock;
    private BigDecimal maxStock;
    /** low 缺货 / high 积压 / normal 正常 */
    private String warnType;
}
