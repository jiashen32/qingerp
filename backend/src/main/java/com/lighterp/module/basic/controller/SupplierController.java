package com.lighterp.module.basic.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.basic.dto.PartnerQuery;
import com.lighterp.module.basic.dto.SupplierSaveRequest;
import com.lighterp.module.basic.service.SupplierService;
import com.lighterp.module.basic.vo.OptionVO;
import com.lighterp.module.basic.vo.SupplierVO;
import com.lighterp.module.system.dto.StatusRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "基础资料-供应商")
@RestController
@RequestMapping("/api/basic/suppliers")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierService supplierService;

    @Operation(summary = "供应商分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('basic:supplier:list')")
    public Result<PageResult<SupplierVO>> page(PartnerQuery q) {
        return Result.ok(supplierService.page(q));
    }

    @Operation(summary = "供应商下拉选项（仅启用）")
    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('basic:supplier:list')")
    public Result<List<OptionVO>> options(@RequestParam(required = false) String keyword) {
        return Result.ok(supplierService.options(keyword));
    }

    @Operation(summary = "供应商详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:supplier:list')")
    public Result<SupplierVO> detail(@PathVariable Long id) {
        return Result.ok(supplierService.detail(id));
    }

    @Operation(summary = "新增供应商")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('basic:supplier:add')")
    @OperLog(title = "供应商管理", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody SupplierSaveRequest req) {
        return Result.ok(supplierService.create(req));
    }

    @Operation(summary = "修改供应商")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:supplier:edit')")
    @OperLog(title = "供应商管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SupplierSaveRequest req) {
        supplierService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除供应商")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:supplier:delete')")
    @OperLog(title = "供应商管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        supplierService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "启用/停用供应商")
    @PutMapping("/{id}/status")
    @PreAuthorize("@ss.hasPerm('basic:supplier:status')")
    @OperLog(title = "供应商启停", businessType = BusinessType.UPDATE)
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        supplierService.changeStatus(id, req.getStatus());
        return Result.ok();
    }
}
