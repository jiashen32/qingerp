package com.lighterp.common.enums;

import lombok.Getter;

@Getter
public enum PaymentType {
    RECEIPT(1, "收款"),
    PAYMENT(2, "付款");

    private final int code;
    private final String label;

    PaymentType(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static String labelOf(Integer code) {
        if (code == null) {
            return "";
        }
        for (PaymentType t : values()) {
            if (t.code == code) {
                return t.label;
            }
        }
        return "";
    }

    public static String methodLabel(Integer method) {
        if (method == null) {
            return "";
        }
        switch (method) {
            case 1:
                return "现金";
            case 2:
                return "银行转账";
            case 3:
                return "微信";
            case 4:
                return "支付宝";
            case 5:
                return "其他";
            default:
                return "";
        }
    }
}
