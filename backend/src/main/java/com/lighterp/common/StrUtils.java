package com.lighterp.common;

import java.util.regex.Pattern;

/**
 * 字符串工具。
 */
public final class StrUtils {

    private static final Pattern PASSWORD_FIELD = Pattern.compile(
            "(\"(?:password|oldPassword|newPassword|confirmPassword|passwordHash)\"\\s*:\\s*)\"(?:[^\"\\\\]|\\\\.)*\"");

    private StrUtils() {
    }

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    public static boolean isNotBlank(String s) {
        return !isBlank(s);
    }

    /**
     * 生成 LIKE 模糊查询参数（已含首尾 %），并转义 \ % _ 三个通配符。
     * 空白关键字返回 null（调用方据此跳过该条件）。
     */
    public static String like(String keyword) {
        if (isBlank(keyword)) {
            return null;
        }
        String k = keyword.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + k + "%";
    }

    /**
     * 把 JSON 文本中的密码字段值替换为 ******，用于操作日志。
     */
    public static String maskPassword(String text) {
        if (text == null) {
            return null;
        }
        return PASSWORD_FIELD.matcher(text).replaceAll("$1\"******\"");
    }

    /**
     * 截断到指定长度。
     */
    public static String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        return s.substring(0, max);
    }
}
