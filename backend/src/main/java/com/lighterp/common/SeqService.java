package com.lighterp.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 单据编号生成器：{prefix}{yyyyMMdd}{4 位序号}。
 * Redis INCR 为主；当日首次（或 key 丢失）时用数据库当日最大单号回填，避免与已存在单号冲突。
 */
@Service
public class SeqService {

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final RedisService redis;

    @Autowired
    public SeqService(RedisService redis) {
        this.redis = redis;
    }

    public String nextNo(String prefix, Supplier<String> maxNoSupplier) {
        LocalDate today = LocalDate.now();
        String day = today.format(DAY_FMT);
        String key = CacheKeys.seq(prefix, day);
        Long seq = redis.increment(key);
        long cur = seq == null ? 0L : seq;
        if (cur == 1L) {
            redis.expire(key, 2, TimeUnit.DAYS);
            String maxNo = maxNoSupplier.get();
            long max = parseTail(maxNo, prefix + day);
            if (max > 0) {
                cur = max + 1;
                redis.set(key, String.valueOf(cur), 2, TimeUnit.DAYS);
            }
        }
        return prefix + day + String.format("%04d", cur);
    }

    /**
     * 解析单号尾部序号：仅当单号以 dayPrefix 开头时返回尾部数字，否则返回 0。
     */
    public static long parseTail(String no, String dayPrefix) {
        if (no == null || dayPrefix == null || !no.startsWith(dayPrefix)) {
            return 0L;
        }
        String tail = no.substring(dayPrefix.length());
        if (tail.isEmpty() || tail.length() > 6) {
            return 0L;
        }
        for (int i = 0; i < tail.length(); i++) {
            if (!Character.isDigit(tail.charAt(i))) {
                return 0L;
            }
        }
        return Long.parseLong(tail);
    }
}
