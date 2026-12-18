package com.lighterp.common;

import lombok.Getter;

/**
 * 业务异常：code 直接映射为 HTTP 状态码。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String msg) {
        super(msg);
        this.code = ErrorCode.BAD_REQUEST.getCode();
    }

    public BizException(ErrorCode ec, String msg) {
        super(msg);
        this.code = ec.getCode();
    }

    public BizException(int code, String msg) {
        super(msg);
        this.code = code;
    }
}
