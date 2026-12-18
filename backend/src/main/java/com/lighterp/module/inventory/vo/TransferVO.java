package com.lighterp.module.inventory.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class TransferVO {

    private Long id;
    private String transferNo;
    private Long fromWarehouseId;
    private String fromWarehouseName;
    private Long toWarehouseId;
    private String toWarehouseName;
    private LocalDate transferDate;
    private Integer status;
    private String statusName;
    private String remark;
    private Long auditBy;
    private LocalDateTime auditTime;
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
        private BigDecimal costPrice;
    }
}
