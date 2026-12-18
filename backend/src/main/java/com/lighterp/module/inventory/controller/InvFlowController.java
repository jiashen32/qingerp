package com.lighterp.module.inventory.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.module.inventory.dto.FlowQuery;
import com.lighterp.module.inventory.service.StockQueryService;
import com.lighterp.module.inventory.vo.FlowVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存流水查询接口。
 * 权限码 inventory:flow:list。
 */
@Tag(name = "库存管理-库存流水")
@RestController
@RequestMapping("/api/inventory/flows")
@RequiredArgsConstructor
public class InvFlowController {

    private final StockQueryService stockQueryService;

    @Operation(summary = "库存流水分页（仓库/商品/业务类型/日期）")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:flow:list')")
    public Result<PageResult<FlowVO>> page(FlowQuery q) {
        return Result.ok(stockQueryService.flowPage(q));
    }
}
