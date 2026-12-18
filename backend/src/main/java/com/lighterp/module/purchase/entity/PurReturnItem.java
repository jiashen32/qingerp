package com.lighterp.module.purchase.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 采购退货单明细（pur_return_item）。
 */
@Getter
@Setter
@TableName("pur_return_item")
public class PurReturnItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long returnId;
    private Long sourceItemId;
    private Long productId;
    private BigDecimal qty;
    private BigDecimal price;
    private BigDecimal amount;
    private BigDecimal costPrice;
    private BigDecimal costAmount;
}
