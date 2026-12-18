package com.lighterp.common;

/**
 * Redis Key 统一命名规范：lighterp:{模块}:{用途}:{标识}
 */
public final class CacheKeys {

    public static final String PREFIX = "lighterp:";

    private CacheKeys() {
    }

    public static String token(String jti) {
        return PREFIX + "auth:token:" + jti;
    }

    public static String userTokens(Long userId) {
        return PREFIX + "auth:tokens:" + userId;
    }

    public static String captcha(String uuid) {
        return PREFIX + "auth:captcha:" + uuid;
    }

    public static String loginFail(String username) {
        return PREFIX + "auth:fail:" + username;
    }

    public static String loginRate(String ip) {
        return PREFIX + "ratelimit:login:" + ip;
    }

    public static String bind(String ticket) {
        return PREFIX + "auth:bind:" + ticket;
    }

    public static String seq(String prefix, String yyyyMMdd) {
        return PREFIX + "seq:" + prefix + ":" + yyyyMMdd;
    }

    public static String dashboard() {
        return PREFIX + "cache:dashboard";
    }

    public static String brief() {
        return PREFIX + "cache:brief";
    }

    public static String warehouses() {
        return PREFIX + "cache:basic:warehouses";
    }

    public static String categories() {
        return PREFIX + "cache:basic:categories";
    }

    public static String stock(Long warehouseId, Long productId) {
        return PREFIX + "stock:" + warehouseId + ":" + productId;
    }

    public static String stockDetail(Long productId) {
        return PREFIX + "stock:detail:" + productId;
    }

    public static String repeat(String user, String method, String md5) {
        return PREFIX + "repeat:" + user + ":" + method + ":" + md5;
    }
}
