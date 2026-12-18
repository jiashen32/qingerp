package com.lighterp.module.purchase.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.purchase.dto.PurReturnQuery;
import com.lighterp.module.purchase.dto.ReturnSaveRequest;
import com.lighterp.module.purchase.service.PurReturnService;
import com.lighterp.module.purchase.vo.PurReturnDetailVO;
import com.lighterp.module.purchase.vo.PurReturnVO;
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

@Tag(name = "采购管理-采购退货")
@RestController
@RequestMapping("/api/purchase/returns")
@RequiredArgsConstructor
public class PurReturnController {

    private final PurReturnService purReturnService;

    @Operation(summary = "采购退货单分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('purchase:return:list')")
    public Result<PageResult<PurReturnVO>> page(PurReturnQuery q) {
        return Result.ok(purReturnService.page(q));
    }

    @Operation(summary = "采购退货单详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('purchase:return:query')")
    public Result<PurReturnDetailVO> detail(@PathVariable Long id) {
        return Result.ok(purReturnService.detail(id));
    }

    @Operation(summary = "新增采购退货单（草稿）")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('purchase:return:add')")
    @OperLog(title = "采购退货", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody ReturnSaveRequest req) {
        return Result.ok(purReturnService.create(req));
    }

    @Operation(summary = "修改采购退货单（草稿）")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('purchase:return:edit')")
    @OperLog(title = "采购退货", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ReturnSaveRequest req) {
        purReturnService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除采购退货单（草稿）")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('purchase:return:delete')")
    @OperLog(title = "采购退货", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        purReturnService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "审核采购退货单")
    @PostMapping("/{id}/audit")
    @PreAuthorize("@ss.hasPerm('purchase:return:audit')")
    @OperLog(title = "采购退货", businessType = BusinessType.AUDIT)
    @RepeatSubmit(interval = 2000)
    public Result<Void> audit(@PathVariable Long id) {
        purReturnService.audit(id);
        return Result.ok();
    }

    @Operation(summary = "作废采购退货单")
    @PostMapping("/{id}/void")
    @PreAuthorize("@ss.hasPerm('purchase:return:void')")
    @OperLog(title = "采购退货", businessType = BusinessType.VOID)
    @RepeatSubmit(interval = 2000)
    public Result<Void> voidOrder(@PathVariable Long id) {
        purReturnService.voidOrder(id);
        return Result.ok();
    }
}
