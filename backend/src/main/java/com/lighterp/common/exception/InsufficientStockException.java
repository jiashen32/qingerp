package com.lighterp.common.exception;

import com.lighterp.common.BizException;

import java.math.BigDecimal;

/**
 * 库存不足异常（业务异常，HTTP 400）。
 */
public class InsufficientStockException extends BizException {

    public InsufficientStockException(String productName, BigDecimal current, BigDecimal need) {
        super("商品【" + productName + "】库存不足（当前 " + plain(current) + "，需要 " + plain(need) + "）");
    }

    private static String plain(BigDecimal v) {
        if (v == null) {
            return "0";
        }
        return v.stripTrailingZeros().toPlainString();
    }
}
