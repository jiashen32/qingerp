package com.lighterp.module.sales.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.sales.dto.SalReturnQuery;
import com.lighterp.module.sales.dto.SalReturnSaveRequest;
import com.lighterp.module.sales.service.SalReturnService;
import com.lighterp.module.sales.vo.SalReturnDetailVO;
import com.lighterp.module.sales.vo.SalReturnVO;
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

@Tag(name = "销售管理-销售退货")
@RestController
@RequestMapping("/api/sales/returns")
@RequiredArgsConstructor
public class SalReturnController {

    private final SalReturnService salReturnService;

    @Operation(summary = "销售退货单分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('sales:return:list')")
    public Result<PageResult<SalReturnVO>> page(SalReturnQuery q) {
        return Result.ok(salReturnService.page(q));
    }

    @Operation(summary = "销售退货单详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:return:query')")
    public Result<SalReturnDetailVO> detail(@PathVariable Long id) {
        return Result.ok(salReturnService.detail(id));
    }

    @Operation(summary = "新增销售退货单（草稿）")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('sales:return:add')")
    @OperLog(title = "销售退货", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody SalReturnSaveRequest req) {
        return Result.ok(salReturnService.create(req));
    }

    @Operation(summary = "修改销售退货单（草稿）")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:return:edit')")
    @OperLog(title = "销售退货", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SalReturnSaveRequest req) {
        salReturnService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除销售退货单（草稿）")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:return:delete')")
    @OperLog(title = "销售退货", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        salReturnService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "审核销售退货单")
    @PostMapping("/{id}/audit")
    @PreAuthorize("@ss.hasPerm('sales:return:audit')")
    @OperLog(title = "销售退货", businessType = BusinessType.AUDIT)
    @RepeatSubmit(interval = 2000)
    public Result<Void> audit(@PathVariable Long id) {
        salReturnService.audit(id);
        return Result.ok();
    }

    @Operation(summary = "作废销售退货单")
    @PostMapping("/{id}/void")
    @PreAuthorize("@ss.hasPerm('sales:return:void')")
    @OperLog(title = "销售退货", businessType = BusinessType.VOID)
    @RepeatSubmit(interval = 2000)
    public Result<Void> voidOrder(@PathVariable Long id) {
        salReturnService.voidOrder(id);
        return Result.ok();
    }
}
