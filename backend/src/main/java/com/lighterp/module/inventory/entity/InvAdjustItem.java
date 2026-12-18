package com.lighterp.module.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@TableName("inv_adjust_item")
public class InvAdjustItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long adjustId;
    private Long productId;
    /** 带符号：正=增加，负=减少 */
    private BigDecimal qty;
    private BigDecimal price;
    private BigDecimal amount;
}
