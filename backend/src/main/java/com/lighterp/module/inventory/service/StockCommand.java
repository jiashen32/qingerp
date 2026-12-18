package com.lighterp.module.inventory.service;

import com.lighterp.common.enums.BizType;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 库存变更指令：所有业务模块通过 StockService.stockIn/stockOut 变更库存时传入。
 *
 * @param warehouseId 仓库ID
 * @param productId   商品ID
 * @param quantity    数量（正数）
 * @param price       仅 stockIn 使用：入库单位成本（4 位）；null=自动（当前均价 → 商品参考进价）
 * @param bizType     业务类型
 * @param bizId       来源单据ID
 * @param bizNo       来源单号
 * @param bizDate     来源单据业务日期（写入流水 biz_date，报表按此统计）
 * @param remark      备注
 */
public record StockCommand(
        Long warehouseId,
        Long productId,
        BigDecimal quantity,
        BigDecimal price,
        BizType bizType,
        Long bizId,
        String bizNo,
        LocalDate bizDate,
        String remark) {
}
