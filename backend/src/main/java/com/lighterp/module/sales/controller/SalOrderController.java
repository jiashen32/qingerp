package com.lighterp.module.sales.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.finance.dto.PaymentRequest;
import com.lighterp.module.purchase.vo.ReturnableItemVO;
import com.lighterp.module.sales.dto.SalOrderQuery;
import com.lighterp.module.sales.dto.SalOrderSaveRequest;
import com.lighterp.module.sales.service.SalOrderService;
import com.lighterp.module.sales.vo.SalOrderDetailVO;
import com.lighterp.module.sales.vo.SalOrderVO;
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

import java.util.List;

@Tag(name = "销售管理-销售出库")
@RestController
@RequestMapping("/api/sales/orders")
@RequiredArgsConstructor
public class SalOrderController {

    private final SalOrderService salOrderService;

    @Operation(summary = "销售出库单分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('sales:order:list')")
    public Result<PageResult<SalOrderVO>> page(SalOrderQuery q) {
        return Result.ok(salOrderService.page(q));
    }

    @Operation(summary = "销售出库单详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:order:query')")
    public Result<SalOrderDetailVO> detail(@PathVariable Long id) {
        return Result.ok(salOrderService.detail(id));
    }

    @Operation(summary = "新增销售出库单（草稿）")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('sales:order:add')")
    @OperLog(title = "销售出库", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody SalOrderSaveRequest req) {
        return Result.ok(salOrderService.create(req));
    }

    @Operation(summary = "修改销售出库单（草稿）")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:order:edit')")
    @OperLog(title = "销售出库", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SalOrderSaveRequest req) {
        salOrderService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除销售出库单（草稿）")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:order:delete')")
    @OperLog(title = "销售出库", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        salOrderService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "审核销售出库单")
    @PostMapping("/{id}/audit")
    @PreAuthorize("@ss.hasPerm('sales:order:audit')")
    @OperLog(title = "销售出库", businessType = BusinessType.AUDIT)
    @RepeatSubmit(interval = 2000)
    public Result<Void> audit(@PathVariable Long id) {
        salOrderService.audit(id);
        return Result.ok();
    }

    @Operation(summary = "作废销售出库单")
    @PostMapping("/{id}/void")
    @PreAuthorize("@ss.hasPerm('sales:order:void')")
    @OperLog(title = "销售出库", businessType = BusinessType.VOID)
    @RepeatSubmit(interval = 2000)
    public Result<Void> voidOrder(@PathVariable Long id) {
        salOrderService.voidOrder(id);
        return Result.ok();
    }

    @Operation(summary = "可退明细")
    @GetMapping("/{id}/returnable")
    @PreAuthorize("@ss.hasPerm('sales:order:query')")
    public Result<List<ReturnableItemVO>> returnable(@PathVariable Long id) {
        return Result.ok(salOrderService.returnableItems(id));
    }

    @Operation(summary = "收款登记")
    @PostMapping("/{id}/receipts")
    @PreAuthorize("@ss.hasPerm('sales:order:receipt')")
    @OperLog(title = "销售收款", businessType = BusinessType.RECEIPT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> receipt(@PathVariable Long id, @Valid @RequestBody PaymentRequest req) {
        return Result.ok(salOrderService.receipt(id, req));
    }
}
