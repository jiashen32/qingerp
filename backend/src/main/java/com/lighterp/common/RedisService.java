package com.lighterp.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Redis 操作封装（String 与 JSON 对象）。
 * 读缓存类方法内部捕获 Redis 异常做降级（返回 null / false）；认证类方法直接抛出让调用方处理。
 */
@Service
public class RedisService {

    private final StringRedisTemplate redis;

    @Autowired
    public RedisService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public StringRedisTemplate template() {
        return redis;
    }

    public void set(String key, String value) {
        redis.opsForValue().set(key, value);
    }

    public void set(String key, String value, long ttl, TimeUnit unit) {
        redis.opsForValue().set(key, value, ttl, unit);
    }

    public String get(String key) {
        return redis.opsForValue().get(key);
    }

    /** 读缓存降级版本：Redis 异常时返回 null 并记录警告 */
    public String getQuietly(String key) {
        try {
            return redis.opsForValue().get(key);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public void delete(String... keys) {
        if (keys == null || keys.length == 0) {
            return;
        }
        redis.delete(java.util.Arrays.asList(keys));
    }

    /** 删除缓存降级版本：异常时忽略 */
    public void deleteQuietly(String... keys) {
        try {
            delete(keys);
        } catch (RuntimeException ignored) {
            // 缓存删除失败不影响主流程
        }
    }

    public boolean hasKey(String key) {
        return Boolean.TRUE.equals(redis.hasKey(key));
    }

    public void expire(String key, long ttl, TimeUnit unit) {
        redis.expire(key, ttl, unit);
    }

    public Long increment(String key) {
        return redis.opsForValue().increment(key);
    }

    public boolean setIfAbsent(String key, String value, long timeoutMillis) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, value, timeoutMillis, TimeUnit.MILLISECONDS));
    }

    public void setObject(String key, Object value, long ttl, TimeUnit unit) {
        redis.opsForValue().set(key, JsonUtils.toJson(value), ttl, unit);
    }

    /** 读对象缓存（降级：异常或反序列化失败返回 null） */
    public <T> T getObject(String key, Class<T> type) {
        try {
            String json = redis.opsForValue().get(key);
            if (json == null) {
                return null;
            }
            return JsonUtils.fromJson(json, type);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public <T> T getObject(String key, com.fasterxml.jackson.core.type.TypeReference<T> type) {
        try {
            String json = redis.opsForValue().get(key);
            if (json == null) {
                return null;
            }
            return JsonUtils.fromJson(json, type);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
