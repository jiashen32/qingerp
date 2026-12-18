package com.lighterp.module.inventory.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.inventory.dto.AdjustSaveRequest;
import com.lighterp.module.inventory.dto.DocQuery;
import com.lighterp.module.inventory.service.AdjustService;
import com.lighterp.module.inventory.vo.AdjustVO;
import com.lighterp.security.OperLog;
import com.lighterp.security.RepeatSubmit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存调整单接口：草稿增删改查、审核、作废。
 * 权限码 inventory:adjust:*。
 */
@Tag(name = "库存管理-库存调整")
@RestController
@RequestMapping("/api/inventory/adjusts")
@RequiredArgsConstructor
public class InvAdjustController {

    private final AdjustService adjustService;

    @Operation(summary = "库存调整单分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:adjust:list')")
    public Result<PageResult<AdjustVO>> page(DocQuery q) {
        return Result.ok(adjustService.page(q));
    }

    @Operation(summary = "库存调整单详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:adjust:query')")
    public Result<AdjustVO> detail(@PathVariable Long id) {
        return Result.ok(adjustService.detail(id));
    }

    @Operation(summary = "新增库存调整单（草稿）")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('inventory:adjust:add')")
    @OperLog(title = "库存调整", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody AdjustSaveRequest req) {
        return Result.ok(adjustService.create(req));
    }

    @Operation(summary = "修改库存调整单（草稿）")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:adjust:edit')")
    @OperLog(title = "库存调整", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody AdjustSaveRequest req) {
        adjustService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除库存调整单（草稿）")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:adjust:delete')")
    @OperLog(title = "库存调整", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        adjustService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "审核库存调整单")
    @PostMapping("/{id}/audit")
    @PreAuthorize("@ss.hasPerm('inventory:adjust:audit')")
    @OperLog(title = "库存调整", businessType = BusinessType.AUDIT)
    @RepeatSubmit(interval = 2000)
    public Result<Void> audit(@PathVariable Long id) {
        adjustService.audit(id);
        return Result.ok();
    }

    @Operation(summary = "作废库存调整单")
    @PostMapping("/{id}/void")
    @PreAuthorize("@ss.hasPerm('inventory:adjust:void')")
    @OperLog(title = "库存调整", businessType = BusinessType.VOID)
    @RepeatSubmit(interval = 2000)
    public Result<Void> voidOrder(@PathVariable Long id) {
        adjustService.voidOrder(id);
        return Result.ok();
    }
}
