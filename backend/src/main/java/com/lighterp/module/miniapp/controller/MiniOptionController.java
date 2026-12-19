package com.lighterp.module.miniapp.controller;

import com.lighterp.common.Result;
import com.lighterp.module.basic.service.CustomerService;
import com.lighterp.module.basic.service.ProductService;
import com.lighterp.module.basic.service.SupplierService;
import com.lighterp.module.basic.service.WarehouseService;
import com.lighterp.module.basic.vo.OptionVO;
import com.lighterp.module.basic.vo.ProductOptionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序下拉选项接口：仓库、客户、供应商、商品（仅启用项）。
 * 复用基础资料服务的 options 方法，权限由小程序权限点把关（不依赖 PC 的 basic:*:list）。
 */
@Tag(name = "小程序-下拉选项")
@RestController
@RequestMapping("/api/mini/options")
@RequiredArgsConstructor
@PreAuthorize("@ss.hasAnyPerm('mini:stock:view','mini:sale:create')")
public class MiniOptionController {

    private final WarehouseService warehouseService;
    private final CustomerService customerService;
    private final SupplierService supplierService;
    private final ProductService productService;

    @Operation(summary = "仓库选项（启用）")
    @GetMapping("/warehouses")
    public Result<List<OptionVO>> warehouses() {
        return Result.ok(warehouseService.options());
    }

    @Operation(summary = "客户选项（启用，keyword 匹配名称/编码）")
    @GetMapping("/customers")
    public Result<List<OptionVO>> customers(@RequestParam(required = false) String keyword) {
        return Result.ok(customerService.options(keyword));
    }

    @Operation(summary = "供应商选项（启用，keyword 匹配名称/编码）")
    @GetMapping("/suppliers")
    public Result<List<OptionVO>> suppliers(@RequestParam(required = false) String keyword) {
        return Result.ok(supplierService.options(keyword));
    }

    @Operation(summary = "商品选项（启用，keyword 匹配名称/编码/条码）")
    @GetMapping("/products")
    public Result<List<ProductOptionVO>> products(@RequestParam(required = false) String keyword) {
        return Result.ok(productService.options(keyword));
    }
}
