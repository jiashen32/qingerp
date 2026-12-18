package com.lighterp.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = "unit-test-secret-key-0123456789-abcdefghijklmnopqrstuvwxyz";

    private JwtTokenProvider provider() {
        JwtProperties p = new JwtProperties();
        p.setSecret(SECRET);
        p.setExpireHours(2);
        p.setRefreshMinutes(30);
        return new JwtTokenProvider(p);
    }

    @Test
    void generateAndParseRoundTrip() {
        JwtTokenProvider p = provider();
        String token = p.generateToken(7L, "admin", "pc", "jti-abc");
        Claims c = p.parse(token);
        assertThat(c.get("uid", Number.class).longValue()).isEqualTo(7L);
        assertThat(c.get("username", String.class)).isEqualTo("admin");
        assertThat(c.get("client", String.class)).isEqualTo("pc");
        assertThat(c.getId()).isEqualTo("jti-abc");
        assertThat(c.getSubject()).isEqualTo("7");
        assertThat(c.getExpiration()).isAfter(new Date());
    }

    @Test
    void tamperedTokenThrows() {
        JwtTokenProvider p = provider();
        String token = p.generateToken(1L, "admin", "pc", "j1");
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");
        assertThatThrownBy(() -> p.parse(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenThrows() {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET);
        props.setExpireHours(-1);
        props.setRefreshMinutes(30);
        JwtTokenProvider p = new JwtTokenProvider(props);
        String token = p.generateToken(1L, "admin", "pc", "j1");
        assertThatThrownBy(() -> p.parse(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretIsRejected() {
        JwtProperties props = new JwtProperties();
        props.setSecret("short-secret");
        assertThatThrownBy(() -> new JwtTokenProvider(props)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void arbitraryStringIsRejected() {
        JwtTokenProvider p = provider();
        assertThatThrownBy(() -> p.parse("not-a-jwt")).isInstanceOf(JwtException.class);
    }
}
