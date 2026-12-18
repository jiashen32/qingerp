package com.lighterp.module.purchase.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.finance.dto.PaymentRequest;
import com.lighterp.module.purchase.dto.PurOrderQuery;
import com.lighterp.module.purchase.dto.PurOrderSaveRequest;
import com.lighterp.module.purchase.service.PurOrderService;
import com.lighterp.module.purchase.vo.PurOrderDetailVO;
import com.lighterp.module.purchase.vo.PurOrderVO;
import com.lighterp.module.purchase.vo.ReturnableItemVO;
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

@Tag(name = "采购管理-采购入库")
@RestController
@RequestMapping("/api/purchase/orders")
@RequiredArgsConstructor
public class PurOrderController {

    private final PurOrderService purOrderService;

    @Operation(summary = "采购入库单分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('purchase:order:list')")
    public Result<PageResult<PurOrderVO>> page(PurOrderQuery q) {
        return Result.ok(purOrderService.page(q));
    }

    @Operation(summary = "采购入库单详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('purchase:order:query')")
    public Result<PurOrderDetailVO> detail(@PathVariable Long id) {
        return Result.ok(purOrderService.detail(id));
    }

    @Operation(summary = "新增采购入库单（草稿）")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('purchase:order:add')")
    @OperLog(title = "采购入库", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody PurOrderSaveRequest req) {
        return Result.ok(purOrderService.create(req));
    }

    @Operation(summary = "修改采购入库单（草稿）")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('purchase:order:edit')")
    @OperLog(title = "采购入库", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody PurOrderSaveRequest req) {
        purOrderService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除采购入库单（草稿）")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('purchase:order:delete')")
    @OperLog(title = "采购入库", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        purOrderService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "审核采购入库单")
    @PostMapping("/{id}/audit")
    @PreAuthorize("@ss.hasPerm('purchase:order:audit')")
    @OperLog(title = "采购入库", businessType = BusinessType.AUDIT)
    @RepeatSubmit(interval = 2000)
    public Result<Void> audit(@PathVariable Long id) {
        purOrderService.audit(id);
        return Result.ok();
    }

    @Operation(summary = "作废采购入库单")
    @PostMapping("/{id}/void")
    @PreAuthorize("@ss.hasPerm('purchase:order:void')")
    @OperLog(title = "采购入库", businessType = BusinessType.VOID)
    @RepeatSubmit(interval = 2000)
    public Result<Void> voidOrder(@PathVariable Long id) {
        purOrderService.voidOrder(id);
        return Result.ok();
    }

    @Operation(summary = "可退明细")
    @GetMapping("/{id}/returnable")
    @PreAuthorize("@ss.hasPerm('purchase:order:query')")
    public Result<List<ReturnableItemVO>> returnable(@PathVariable Long id) {
        return Result.ok(purOrderService.returnableItems(id));
    }

    @Operation(summary = "付款登记")
    @PostMapping("/{id}/payments")
    @PreAuthorize("@ss.hasPerm('purchase:order:pay')")
    @OperLog(title = "采购付款", businessType = BusinessType.PAY)
    @RepeatSubmit(interval = 2000)
    public Result<Long> pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest req) {
        return Result.ok(purOrderService.pay(id, req));
    }
}
