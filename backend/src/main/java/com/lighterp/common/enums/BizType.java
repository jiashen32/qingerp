package com.lighterp.common.enums;

import lombok.Getter;

/**
 * 库存业务类型枚举（inv_flow.biz_type）。
 */
@Getter
public enum BizType {
    PURCHASE_IN(1, "采购入库"),
    PURCHASE_RETURN(2, "采购退货"),
    SALES_OUT(3, "销售出库"),
    SALES_RETURN(4, "销售退货"),
    TRANSFER_OUT(5, "调拨出库"),
    TRANSFER_IN(6, "调拨入库"),
    CHECK_GAIN(7, "盘盈"),
    CHECK_LOSS(8, "盘亏"),
    ADJUST_GAIN(9, "调整增"),
    ADJUST_LOSS(10, "调整减");

    private final int code;
    private final String label;

    BizType(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static String labelOf(Integer code) {
        if (code == null) {
            return "";
        }
        for (BizType t : values()) {
            if (t.code == code) {
                return t.label;
            }
        }
        return "";
    }
}
