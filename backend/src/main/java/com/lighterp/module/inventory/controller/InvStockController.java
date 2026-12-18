package com.lighterp.module.inventory.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.module.inventory.dto.StockQuery;
import com.lighterp.module.inventory.service.StockQueryService;
import com.lighterp.module.inventory.vo.StockItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存查询接口：库存分页、商品各仓库存与最近流水。
 * 权限码 inventory:stock:list。
 */
@Tag(name = "库存管理-库存查询")
@RestController
@RequestMapping("/api/inventory/stocks")
@RequiredArgsConstructor
public class InvStockController {

    private final StockQueryService stockQueryService;

    @Operation(summary = "库存分页（按仓库/关键字/预警类型）")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:stock:list')")
    public Result<PageResult<StockItemVO>> page(StockQuery q) {
        return Result.ok(stockQueryService.page(q));
    }

    @Operation(summary = "商品库存详情（各仓库存 + 最近 10 条流水）")
    @GetMapping("/product/{productId}")
    @PreAuthorize("@ss.hasPerm('inventory:stock:list')")
    public Result<StockQueryService.ProductStockDetailVO> productDetail(@PathVariable Long productId) {
        return Result.ok(stockQueryService.productDetail(productId));
    }
}
