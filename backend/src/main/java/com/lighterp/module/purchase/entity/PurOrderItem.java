package com.lighterp.module.purchase.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 采购入库单明细（pur_order_item）。
 */
@Getter
@Setter
@TableName("pur_order_item")
public class PurOrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long productId;
    private BigDecimal qty;
    private BigDecimal price;
    private BigDecimal amount;
    private String remark;
}
