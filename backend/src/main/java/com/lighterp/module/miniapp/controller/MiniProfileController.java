package com.lighterp.module.miniapp.controller;

import com.lighterp.common.Result;
import com.lighterp.module.miniapp.service.MiniAuthService;
import com.lighterp.module.miniapp.vo.MiniProfileVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序个人信息接口：返回用户、角色、权限与默认仓库（GET /api/mini/profile）。
 */
@Tag(name = "小程序-个人信息")
@RestController
@RequestMapping("/api/mini")
@RequiredArgsConstructor
public class MiniProfileController {

    private final MiniAuthService miniAuthService;

    @Operation(summary = "当前登录用户信息（用户、角色、权限、默认仓库）")
    @GetMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    public Result<MiniProfileVO> profile() {
        return Result.ok(miniAuthService.profile());
    }
}
