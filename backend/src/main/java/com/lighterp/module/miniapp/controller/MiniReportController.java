package com.lighterp.module.miniapp.controller;

import com.lighterp.common.Result;
import com.lighterp.module.report.service.ReportService;
import com.lighterp.module.report.vo.BriefVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序经营简报接口：复用报表服务的 BriefVO（含 60 秒 Redis 缓存）。
 * 权限点 mini:report:view（BOSS / ADMIN）。
 */
@Tag(name = "小程序-经营简报")
@RestController
@RequestMapping("/api/mini")
@RequiredArgsConstructor
public class MiniReportController {

    private final ReportService reportService;

    @Operation(summary = "经营简报（今日/本月/库存/预警/7 日趋势/Top3）")
    @GetMapping("/report/brief")
    @PreAuthorize("@ss.hasPerm('mini:report:view')")
    public Result<BriefVO> brief() {
        return Result.ok(reportService.brief());
    }
}
