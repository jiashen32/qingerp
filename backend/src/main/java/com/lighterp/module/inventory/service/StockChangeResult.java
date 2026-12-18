package com.lighterp.module.inventory.service;

import java.math.BigDecimal;

/**
 * 库存变更结果：beforeQty/afterQty 为变动前后结存；price/amount 为本次成本单价与金额；avgCostAfter 为变动后均价。
 */
public record StockChangeResult(
        BigDecimal beforeQty,
        BigDecimal afterQty,
        BigDecimal price,
        BigDecimal amount,
        BigDecimal avgCostAfter) {
}
