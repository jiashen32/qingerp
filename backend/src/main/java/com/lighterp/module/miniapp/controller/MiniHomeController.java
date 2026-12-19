package com.lighterp.module.miniapp.controller;

import com.lighterp.common.Result;
import com.lighterp.module.miniapp.service.MiniHomeService;
import com.lighterp.module.miniapp.vo.MiniHomeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序工作台首页接口：今日/库存指标与 7 日销售趋势。
 */
@Tag(name = "小程序-首页")
@RestController
@RequestMapping("/api/mini")
@RequiredArgsConstructor
public class MiniHomeController {

    private final MiniHomeService miniHomeService;

    @Operation(summary = "工作台首页数据")
    @GetMapping("/home")
    @PreAuthorize("isAuthenticated()")
    public Result<MiniHomeVO> home() {
        return Result.ok(miniHomeService.home());
    }
}
