package com.lighterp.module.miniapp.controller;

import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.module.basic.service.ProductService;
import com.lighterp.module.basic.vo.ProductVO;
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
 * 小程序库存接口：库存分页查询、商品库存详情（各仓 + 近 10 条流水）、条码查商品。
 * 权限点 mini:stock:view（所有小程序角色均具备）。
 */
@Tag(name = "小程序-库存")
@RestController
@RequestMapping("/api/mini")
@RequiredArgsConstructor
public class MiniStockController {

    private final StockQueryService stockQueryService;
    private final ProductService productService;

    @Operation(summary = "库存分页（keyword / warehouseId / warnType）")
    @GetMapping("/stocks")
    @PreAuthorize("@ss.hasPerm('mini:stock:view')")
    public Result<PageResult<StockItemVO>> stocks(StockQuery q) {
        return Result.ok(stockQueryService.page(q));
    }

    @Operation(summary = "商品库存详情（各仓库存 + 最近 10 条流水）")
    @GetMapping("/stocks/{productId}")
    @PreAuthorize("@ss.hasPerm('mini:stock:view')")
    public Result<StockQueryService.ProductStockDetailVO> productDetail(@PathVariable Long productId) {
        StockQueryService.ProductStockDetailVO detail = stockQueryService.productDetail(productId);
        if (detail == null || detail.getProductId() == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
        return Result.ok(detail);
    }

    @Operation(summary = "按条码查商品（不存在返回 404）")
    @GetMapping("/stocks/barcode/{barcode}")
    @PreAuthorize("@ss.hasPerm('mini:stock:view')")
    public Result<ProductVO> byBarcode(@PathVariable String barcode) {
        return Result.ok(productService.byBarcode(barcode));
    }
}
