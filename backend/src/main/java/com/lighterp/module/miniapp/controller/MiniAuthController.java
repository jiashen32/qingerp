package com.lighterp.module.miniapp.controller;

import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.miniapp.dto.MiniBindRequest;
import com.lighterp.module.miniapp.dto.MiniDevLoginRequest;
import com.lighterp.module.miniapp.dto.MiniLoginRequest;
import com.lighterp.module.miniapp.service.MiniAuthService;
import com.lighterp.module.miniapp.vo.MiniLoginVO;
import com.lighterp.module.system.dto.PasswordUpdateRequest;
import com.lighterp.module.system.service.AuthService;
import com.lighterp.security.OperLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序认证接口：微信登录、账号绑定、开发模式登录（仅 mock）、退出、解绑、修改密码。
 * /auth/login、/auth/bind、/auth/dev-login 在 SecurityConfig 白名单内，其余需登录。
 */
@Tag(name = "小程序-认证")
@RestController
@RequestMapping("/api/mini/auth")
@RequiredArgsConstructor
public class MiniAuthController {

    private final MiniAuthService miniAuthService;
    private final AuthService authService;

    @Operation(summary = "微信登录（未绑定返回 needBind + bindTicket）")
    @PostMapping("/login")
    public Result<MiniLoginVO> login(@Valid @RequestBody MiniLoginRequest req, HttpServletRequest request) {
        return Result.ok(miniAuthService.login(req, request));
    }

    @Operation(summary = "首次登录绑定 ERP 账号并签发 token")
    @PostMapping("/bind")
    public Result<MiniLoginVO> bind(@Valid @RequestBody MiniBindRequest req, HttpServletRequest request) {
        return Result.ok(miniAuthService.bind(req, request));
    }

    @Operation(summary = "开发模式账号密码登录（仅 mock 模式开放）")
    @PostMapping("/dev-login")
    public Result<MiniLoginVO> devLogin(@Valid @RequestBody MiniDevLoginRequest req, HttpServletRequest request) {
        return Result.ok(miniAuthService.devLogin(req, request));
    }

    @Operation(summary = "退出登录（撤销当前 token）")
    @PostMapping("/logout")
    @OperLog(title = "小程序退出登录", businessType = BusinessType.OTHER)
    public Result<Void> logout() {
        miniAuthService.logout();
        return Result.ok();
    }

    @Operation(summary = "解绑微信（清空当前用户 openid）")
    @PostMapping("/unbind")
    @OperLog(title = "小程序解绑微信", businessType = BusinessType.UPDATE)
    public Result<Void> unbind() {
        miniAuthService.unbind();
        return Result.ok();
    }

    @Operation(summary = "修改当前用户密码（改密后所有 token 失效）")
    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    @OperLog(title = "小程序修改密码", businessType = BusinessType.UPDATE)
    public Result<Void> updatePassword(@Valid @RequestBody PasswordUpdateRequest req) {
        authService.updatePassword(req);
        return Result.ok();
    }
}
