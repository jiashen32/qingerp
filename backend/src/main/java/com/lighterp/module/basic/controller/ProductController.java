package com.lighterp.module.basic.controller;

import com.alibaba.excel.EasyExcel;
import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.basic.dto.ProductQuery;
import com.lighterp.module.basic.dto.ProductSaveRequest;
import com.lighterp.module.basic.service.ProductExcelService;
import com.lighterp.module.basic.service.ProductService;
import com.lighterp.module.basic.vo.ProductOptionVO;
import com.lighterp.module.basic.vo.ProductVO;
import com.lighterp.module.system.dto.StatusRequest;
import com.lighterp.security.OperLog;
import com.lighterp.security.RepeatSubmit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "基础资料-商品")
@RestController
@RequestMapping("/api/basic/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final ProductExcelService productExcelService;

    @Operation(summary = "商品分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('basic:product:list')")
    public Result<PageResult<ProductVO>> page(ProductQuery q) {
        return Result.ok(productService.page(q));
    }

    @Operation(summary = "商品下拉选项（仅启用）")
    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('basic:product:list')")
    public Result<List<ProductOptionVO>> options(@RequestParam(required = false) String keyword) {
        return Result.ok(productService.options(keyword));
    }

    @Operation(summary = "按条码查商品")
    @GetMapping("/barcode/{barcode}")
    @PreAuthorize("@ss.hasPerm('basic:product:list')")
    public Result<ProductVO> byBarcode(@PathVariable String barcode) {
        return Result.ok(productService.byBarcode(barcode));
    }

    @Operation(summary = "商品详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:product:list')")
    public Result<ProductVO> detail(@PathVariable Long id) {
        return Result.ok(productService.detail(id));
    }

    @Operation(summary = "新增商品")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('basic:product:add')")
    @OperLog(title = "商品管理", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody ProductSaveRequest req) {
        return Result.ok(productService.create(req));
    }

    @Operation(summary = "修改商品")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:product:edit')")
    @OperLog(title = "商品管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ProductSaveRequest req) {
        productService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除商品")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:product:delete')")
    @OperLog(title = "商品管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "启用/停用商品")
    @PutMapping("/{id}/status")
    @PreAuthorize("@ss.hasPerm('basic:product:status')")
    @OperLog(title = "商品启停", businessType = BusinessType.UPDATE)
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        productService.changeStatus(id, req.getStatus());
        return Result.ok();
    }

    @Operation(summary = "导入商品（Excel）")
    @PostMapping("/import")
    @PreAuthorize("@ss.hasPerm('basic:product:import')")
    @OperLog(title = "商品导入", businessType = BusinessType.IMPORT)
    @RepeatSubmit(interval = 2000)
    public Result<ProductExcelService.ImportResult> importExcel(@RequestParam("file") MultipartFile file) {
        return Result.ok(productExcelService.importExcel(file));
    }

    @Operation(summary = "导出商品（Excel）")
    @GetMapping("/export")
    @PreAuthorize("@ss.hasPerm('basic:product:export')")
    @OperLog(title = "商品导出", businessType = BusinessType.EXPORT)
    public void export(HttpServletResponse response) throws IOException {
        writeXlsx(response, "商品列表", productExcelService.exportRows());
    }

    static void writeXlsx(HttpServletResponse response, String filename, List<?> rows) throws IOException {
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encoded + ".xlsx");
        EasyExcel.write(response.getOutputStream(), rows.isEmpty() ? ProductExcelService.ProductExportRow.class : rows.get(0).getClass())
                .sheet("Sheet1").doWrite(rows);
    }
}
