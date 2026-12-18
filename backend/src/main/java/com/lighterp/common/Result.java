package com.lighterp.common;

import lombok.Getter;
import lombok.Setter;

/**
 * 统一返回体：HTTP 状态码与 code 一致。
 */
@Getter
@Setter
public class Result<T> {

    private int code;
    private String msg;
    private T data;
    private long timestamp;

    public Result() {
        this.timestamp = System.currentTimeMillis();
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = ErrorCode.SUCCESS.getCode();
        r.msg = ErrorCode.SUCCESS.getMsg();
        r.data = data;
        return r;
    }

    public static <T> Result<T> fail(ErrorCode ec) {
        return fail(ec.getCode(), ec.getMsg());
    }

    public static <T> Result<T> fail(ErrorCode ec, String msg) {
        return fail(ec.getCode(), msg);
    }

    public static <T> Result<T> fail(int code, String msg) {
        Result<T> r = new Result<>();
        r.code = code;
        r.msg = msg;
        return r;
    }
}
