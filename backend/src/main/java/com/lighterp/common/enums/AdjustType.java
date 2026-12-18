package com.lighterp.common.enums;

import lombok.Getter;

@Getter
public enum AdjustType {
    GAIN(1, "盘盈"),
    LOSS(2, "盘亏"),
    DAMAGE(3, "报损"),
    OVERFLOW(4, "报溢"),
    OTHER(5, "其他");

    private final int code;
    private final String label;

    AdjustType(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static String labelOf(Integer code) {
        if (code == null) {
            return "";
        }
        for (AdjustType t : values()) {
            if (t.code == code) {
                return t.label;
            }
        }
        return "";
    }
}
