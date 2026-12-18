package com.lighterp.common.enums;

import lombok.Getter;

/**
 * 单据通用状态机：0 草稿 / 1 已生效 / 2 已作废。
 */
@Getter
public enum OrderStatus {
    DRAFT(0, "草稿"),
    EFFECTIVE(1, "已生效"),
    VOIDED(2, "已作废");

    private final int code;
    private final String label;

    OrderStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static String labelOf(Integer code) {
        if (code == null) {
            return "";
        }
        for (OrderStatus s : values()) {
            if (s.code == code) {
                return s.label;
            }
        }
        return "";
    }
}
