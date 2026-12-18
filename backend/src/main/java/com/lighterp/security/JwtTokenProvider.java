package com.lighterp.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 生成与解析（HS256）。
 */
public class JwtTokenProvider {

    private final SecretKey key;
    private final long expireMillis;

    public JwtTokenProvider(JwtProperties props) {
        if (props.getSecret() == null || props.getSecret().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("lighterp.jwt.secret 至少需要 32 字节");
        }
        this.key = Keys.hmacShaKeyFor(props.getSecret().getBytes(StandardCharsets.UTF_8));
        this.expireMillis = props.getExpireHours() * 3600_000L;
    }

    public String generateToken(Long userId, String username, String client, String jti) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .id(jti)
                .subject(String.valueOf(userId))
                .claim("uid", userId)
                .claim("username", username)
                .claim("client", client)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expireMillis))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * 解析并校验 token；非法或过期抛 JwtException。
     */
    public Claims parse(String token) {
        try {
            return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        } catch (JwtException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new JwtException("无效的 token", e);
        }
    }

    public long getExpireSeconds() {
        return expireMillis / 1000L;
    }
}
