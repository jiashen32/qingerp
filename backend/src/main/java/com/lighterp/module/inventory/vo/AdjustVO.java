package com.lighterp.module.inventory.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class AdjustVO {

    private Long id;
    private String adjustNo;
    private Long warehouseId;
    private String warehouseName;
    private Integer adjustType;
    private String adjustTypeName;
    private String reason;
    private Integer status;
    private String statusName;
    private String remark;
    private Long auditBy;
    private LocalDateTime auditTime;
    private String createByName;
    private LocalDateTime createTime;

    private List<Item> items = new ArrayList<>();

    @Getter
    @Setter
    public static class Item {
        private Long id;
        private Long productId;
        private String skuNo;
        private String productName;
        private String spec;
        private String unit;
        private BigDecimal qty;
        private BigDecimal price;
        private BigDecimal amount;
    }
}
