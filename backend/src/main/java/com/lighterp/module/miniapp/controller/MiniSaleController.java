package com.lighterp.module.miniapp.controller;

import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.miniapp.dto.MiniSaleOrderRequest;
import com.lighterp.module.miniapp.service.MiniOrderFacade;
import com.lighterp.module.miniapp.vo.MiniOrderCreatedVO;
import com.lighterp.security.OperLog;
import com.lighterp.security.RepeatSubmit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序移动开单接口：生成并立即审核销售出库单。
 * 权限点 mini:sale:create（SALES / ADMIN）。
 */
@Tag(name = "小程序-移动开单")
@RestController
@RequestMapping("/api/mini")
@RequiredArgsConstructor
public class MiniSaleController {

    private final MiniOrderFacade miniOrderFacade;

    @Operation(summary = "移动开单（生成销售出库单并立即审核）")
    @PostMapping("/sale-orders")
    @PreAuthorize("@ss.hasPerm('mini:sale:create')")
    @OperLog(title = "小程序移动开单", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<MiniOrderCreatedVO> create(@Valid @RequestBody MiniSaleOrderRequest req) {
        return Result.ok(miniOrderFacade.createSaleOrder(req));
    }
}
