package com.lighterp.module.inventory.service;

import com.lighterp.module.inventory.entity.InvStock;

import java.math.BigDecimal;

/**
 * 库存读模型（Redis 缓存值）。
 */
public record StockSnapshotVO(Long warehouseId, Long productId, BigDecimal quantity, BigDecimal avgCost) {

    public static StockSnapshotVO of(InvStock s) {
        return new StockSnapshotVO(s.getWarehouseId(), s.getProductId(), s.getQuantity(), s.getAvgCost());
    }
}
