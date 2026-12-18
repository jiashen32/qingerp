package com.lighterp.module.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@TableName("inv_transfer_item")
public class InvTransferItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long transferId;
    private Long productId;
    private BigDecimal qty;
    private BigDecimal costPrice;
}
