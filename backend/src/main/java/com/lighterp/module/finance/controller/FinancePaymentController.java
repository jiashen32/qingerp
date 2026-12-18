package com.lighterp.module.finance.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.module.finance.dto.PaymentQuery;
import com.lighterp.module.finance.service.FinancePaymentService;
import com.lighterp.module.finance.vo.PaymentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 收付款记录查询接口。
 * 数据范围按登录用户角色在服务层强制过滤（SALES 仅收款 / PURCHASER 仅付款 / 其余全部）。
 */
@Tag(name = "财务管理-收付款记录")
@RestController
@RequestMapping("/api/finance/payments")
@RequiredArgsConstructor
public class FinancePaymentController {

    private final FinancePaymentService financePaymentService;

    @Operation(summary = "收付款记录分页（类型/关键字/日期筛选）")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('finance:payment:list')")
    public Result<PageResult<PaymentVO>> page(PaymentQuery q) {
        return Result.ok(financePaymentService.page(q));
    }

    @Operation(summary = "收付款记录详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('finance:payment:query')")
    public Result<PaymentVO> detail(@PathVariable Long id) {
        return Result.ok(financePaymentService.detail(id));
    }
}
