package com.lighterp.module.sales.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 销售退货单明细（sal_return_item）。
 */
@Getter
@Setter
@TableName("sal_return_item")
public class SalReturnItem {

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
