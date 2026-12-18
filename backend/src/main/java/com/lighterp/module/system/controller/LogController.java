package com.lighterp.module.system.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.module.system.dto.LogQuery;
import com.lighterp.module.system.entity.SysLoginLog;
import com.lighterp.module.system.entity.SysOperLog;
import com.lighterp.module.system.service.LogQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "系统管理-日志")
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class LogController {

    private final LogQueryService logQueryService;

    @Operation(summary = "操作日志分页")
    @GetMapping("/oper-logs")
    @PreAuthorize("@ss.hasPerm('system:operlog:list')")
    public Result<PageResult<SysOperLog>> operLogs(LogQuery q) {
        return Result.ok(logQueryService.operLogs(q));
    }

    @Operation(summary = "清空操作日志")
    @DeleteMapping("/oper-logs/clear")
    @PreAuthorize("@ss.hasPerm('system:operlog:clear')")
    public Result<Void> clearOperLogs() {
        logQueryService.clearOperLogs();
        return Result.ok();
    }

    @Operation(summary = "登录日志分页")
    @GetMapping("/login-logs")
    @PreAuthorize("@ss.hasPerm('system:loginlog:list')")
    public Result<PageResult<SysLoginLog>> loginLogs(LogQuery q) {
        return Result.ok(logQueryService.loginLogs(q));
    }
}
