package com.lighterp.module.inventory.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.inventory.dto.DocQuery;
import com.lighterp.module.inventory.dto.TransferSaveRequest;
import com.lighterp.module.inventory.service.TransferService;
import com.lighterp.module.inventory.vo.TransferVO;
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
 * 库存调拨单接口：草稿增删改查、审核、作废。
 * 权限码 inventory:transfer:*。
 */
@Tag(name = "库存管理-库存调拨")
@RestController
@RequestMapping("/api/inventory/transfers")
@RequiredArgsConstructor
public class InvTransferController {

    private final TransferService transferService;

    @Operation(summary = "库存调拨单分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:transfer:list')")
    public Result<PageResult<TransferVO>> page(DocQuery q) {
        return Result.ok(transferService.page(q));
    }

    @Operation(summary = "库存调拨单详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:transfer:query')")
    public Result<TransferVO> detail(@PathVariable Long id) {
        return Result.ok(transferService.detail(id));
    }

    @Operation(summary = "新增库存调拨单（草稿）")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('inventory:transfer:add')")
    @OperLog(title = "库存调拨", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody TransferSaveRequest req) {
        return Result.ok(transferService.create(req));
    }

    @Operation(summary = "修改库存调拨单（草稿）")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:transfer:edit')")
    @OperLog(title = "库存调拨", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody TransferSaveRequest req) {
        transferService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除库存调拨单（草稿）")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:transfer:delete')")
    @OperLog(title = "库存调拨", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        transferService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "审核库存调拨单")
    @PostMapping("/{id}/audit")
    @PreAuthorize("@ss.hasPerm('inventory:transfer:audit')")
    @OperLog(title = "库存调拨", businessType = BusinessType.AUDIT)
    @RepeatSubmit(interval = 2000)
    public Result<Void> audit(@PathVariable Long id) {
        transferService.audit(id);
        return Result.ok();
    }

    @Operation(summary = "作废库存调拨单")
    @PostMapping("/{id}/void")
    @PreAuthorize("@ss.hasPerm('inventory:transfer:void')")
    @OperLog(title = "库存调拨", businessType = BusinessType.VOID)
    @RepeatSubmit(interval = 2000)
    public Result<Void> voidOrder(@PathVariable Long id) {
        transferService.voidOrder(id);
        return Result.ok();
    }
}
