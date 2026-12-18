package com.lighterp.module.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@TableName("inv_check_item")
public class InvCheckItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long checkId;
    private Long productId;
    /** 账面数量（创建快照；审核时按实时库存重算） */
    private BigDecimal bookQty;
    /** 实盘数量（空表示未盘） */
    private BigDecimal actualQty;
    private BigDecimal diffQty;
    private BigDecimal costPrice;
}
