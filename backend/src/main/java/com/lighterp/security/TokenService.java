package com.lighterp.security;

import com.lighterp.common.CacheKeys;
import com.lighterp.common.RedisService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 登录态管理：JWT 的 jti 写入 Redis（滑动续期），登出删除即失效。
 * 登录态不做降级：Redis 不可用时认证失败（安全优先）。
 */
@Service
@RequiredArgsConstructor
public class TokenService {

    private final RedisService redis;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;

    public TokenInfo createToken(Long userId, String username, String client) {
        String jti = UUID.randomUUID().toString().replace("-", "");
        String token = jwtTokenProvider.generateToken(userId, username, client, jti);
        String value = userId + ":" + client;
        redis.set(CacheKeys.token(jti), value, jwtProperties.getRefreshMinutes(), TimeUnit.MINUTES);
        // 用户 -> jti 集合，用于改密/禁用/登出时批量失效
        String userKey = CacheKeys.userTokens(userId);
        redis.template().opsForSet().add(userKey, jti);
        redis.expire(userKey, 1, TimeUnit.DAYS);
        return new TokenInfo(token, jwtTokenProvider.getExpireSeconds(), jti, userId, username, client);
    }

    /**
     * 校验登录态并滑动续期；不存在或已失效返回 false。
     */
    public boolean validateAndRenew(String jti) {
        String key = CacheKeys.token(jti);
        if (!redis.hasKey(key)) {
            return false;
        }
        redis.expire(key, jwtProperties.getRefreshMinutes(), TimeUnit.MINUTES);
        return true;
    }

    public void revoke(String jti) {
        redis.delete(CacheKeys.token(jti));
    }

    public void revokeAllOfUser(Long userId) {
        String userKey = CacheKeys.userTokens(userId);
        var members = redis.template().opsForSet().members(userKey);
        if (members != null && !members.isEmpty()) {
            for (String jti : members) {
                redis.delete(CacheKeys.token(jti));
            }
        }
        redis.delete(userKey);
    }

    @Getter
    @AllArgsConstructor
    public static class TokenInfo {
        private final String token;
        private final long expiresIn;
        private final String jti;
        private final Long userId;
        private final String username;
        private final String client;
    }
}
