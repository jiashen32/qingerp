package com.lighterp.module.inventory.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.module.inventory.dto.WarningQuery;
import com.lighterp.module.inventory.service.WarningService;
import com.lighterp.module.inventory.vo.WarningVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存预警查询接口：缺货（low）与积压（high）。
 * 权限码 inventory:warning:list。
 */
@Tag(name = "库存管理-库存预警")
@RestController
@RequestMapping("/api/inventory/warnings")
@RequiredArgsConstructor
public class InvWarningController {

    private final WarningService warningService;

    @Operation(summary = "库存预警分页（type=low/high/all）")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:warning:list')")
    public Result<PageResult<WarningVO>> page(WarningQuery q) {
        return Result.ok(warningService.page(q));
    }
}
