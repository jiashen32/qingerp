package com.lighterp.module.inventory.service;

import com.lighterp.common.enums.BizType;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 库存服务：所有库存变更的唯一入口（行锁 + 移动加权平均 + 流水）。
 * 约定 §5。
 */
public interface StockService {

    /**
     * 入库：移动加权平均更新 avg_cost 与 quantity，写 inv_flow(direction=1)。
     * 必须在调用方事务内执行（PROPAGATION_MANDATORY）。
     */
    StockChangeResult stockIn(StockCommand cmd);

    /**
     * 出库：库存不足抛 InsufficientStockException；按当前均价计成本；均价不变；写 inv_flow(direction=-1)。
     * 必须在调用方事务内执行。
     */
    StockChangeResult stockOut(StockCommand cmd);

    /** 仅加锁读取当前库存（不做变更），供特殊校验使用 */
    StockSnapshot getForUpdate(Long warehouseId, Long productId);

    /** 库存快照 */
    record StockSnapshot(Long warehouseId, Long productId, BigDecimal quantity, BigDecimal avgCost) {
    }

    /** 便捷构造：入库，price 可空（自动价） */
    static StockCommand in(Long wh, Long productId, BigDecimal qty, BigDecimal price, BizType type,
                           Long bizId, String bizNo, LocalDate bizDate, String remark) {
        return new StockCommand(wh, productId, qty, price, type, bizId, bizNo, bizDate, remark);
    }

    /** 便捷构造：出库 */
    static StockCommand out(Long wh, Long productId, BigDecimal qty, BizType type,
                            Long bizId, String bizNo, LocalDate bizDate, String remark) {
        return new StockCommand(wh, productId, qty, null, type, bizId, bizNo, bizDate, remark);
    }
}
