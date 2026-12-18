package com.lighterp.module.system.controller;

import com.lighterp.common.Result;
import com.lighterp.module.system.dto.LoginRequest;
import com.lighterp.module.system.dto.PasswordUpdateRequest;
import com.lighterp.module.system.service.AuthService;
import com.lighterp.module.system.vo.AuthInfoVO;
import com.lighterp.module.system.vo.CaptchaVO;
import com.lighterp.module.system.vo.TokenVO;
import com.lighterp.security.OperLog;
import com.lighterp.common.enums.BusinessType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "获取图形验证码")
    @GetMapping("/captcha")
    public Result<CaptchaVO> captcha() {
        return Result.ok(authService.captcha());
    }

    @Operation(summary = "账号密码登录")
    @PostMapping("/login")
    public Result<TokenVO> login(@Valid @RequestBody LoginRequest req, HttpServletRequest request) {
        return Result.ok(authService.login(req, request));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    @OperLog(title = "退出登录", businessType = BusinessType.OTHER)
    public Result<Void> logout() {
        authService.logout();
        return Result.ok();
    }

    @Operation(summary = "获取当前登录用户信息（角色、权限、菜单）")
    @GetMapping("/info")
    public Result<AuthInfoVO> info() {
        return Result.ok(authService.info());
    }

    @Operation(summary = "修改当前用户密码")
    @PutMapping("/password")
    @OperLog(title = "修改密码", businessType = BusinessType.UPDATE)
    public Result<Void> updatePassword(@Valid @RequestBody PasswordUpdateRequest req) {
        authService.updatePassword(req);
        return Result.ok();
    }
}
