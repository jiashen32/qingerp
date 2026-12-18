package com.lighterp.security;

import com.lighterp.common.StrUtils;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT 认证过滤器：解析 Bearer token → 校验 Redis 登录态并续期 → 加载 LoginUser 放入 SecurityContext。
 * 解析失败或登录态失效不直接返回错误，而是放行给 EntryPoint 统一处理 401。
 */
@Slf4j
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final TokenService tokenService;
    private final ObjectProvider<UserAuthLoader> authLoaderProvider;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, TokenService tokenService,
                                   ObjectProvider<UserAuthLoader> authLoaderProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.tokenService = tokenService;
        this.authLoaderProvider = authLoaderProvider;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (StrUtils.isNotBlank(header) && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            try {
                Claims claims = jwtTokenProvider.parse(token);
                String jti = claims.getId();
                Long uid = claims.get("uid", Number.class).longValue();
                if (jti != null && tokenService.validateAndRenew(jti)) {
                    UserAuthLoader loader = authLoaderProvider.getIfAvailable();
                    LoginUser user = loader == null ? null : loader.loadLoginUser(uid, claims.get("client", String.class), jti);
                    if (user != null && user.isEnabled()) {
                        UsernamePasswordAuthenticationToken auth =
                                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    } else if (user != null) {
                        // 用户已停用：撤销登录态
                        tokenService.revoke(jti);
                    }
                }
            } catch (JwtException | IllegalArgumentException e) {
                log.debug("JWT 校验失败: {}", e.getMessage());
            } catch (RuntimeException e) {
                log.warn("认证过程异常: {}", e.getMessage());
            }
        }
        filterChain.doFilter(request, response);
    }
}
