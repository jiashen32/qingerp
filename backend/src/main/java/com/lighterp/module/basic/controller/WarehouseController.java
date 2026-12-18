package com.lighterp.module.basic.controller;

import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.basic.dto.WarehouseSaveRequest;
import com.lighterp.module.basic.service.WarehouseService;
import com.lighterp.module.basic.vo.OptionVO;
import com.lighterp.module.basic.vo.WarehouseVO;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "基础资料-仓库")
@RestController
@RequestMapping("/api/basic/warehouses")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseService warehouseService;

    @Operation(summary = "仓库列表")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('basic:warehouse:list')")
    public Result<List<WarehouseVO>> list() {
        return Result.ok(warehouseService.list());
    }

    @Operation(summary = "仓库下拉选项（仅启用，带缓存）")
    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('basic:warehouse:list')")
    public Result<List<OptionVO>> options() {
        return Result.ok(warehouseService.options());
    }

    @Operation(summary = "仓库详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:warehouse:list')")
    public Result<WarehouseVO> detail(@PathVariable Long id) {
        return Result.ok(warehouseService.detail(id));
    }

    @Operation(summary = "新增仓库")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('basic:warehouse:add')")
    @OperLog(title = "仓库管理", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody WarehouseSaveRequest req) {
        return Result.ok(warehouseService.create(req));
    }

    @Operation(summary = "修改仓库")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:warehouse:edit')")
    @OperLog(title = "仓库管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody WarehouseSaveRequest req) {
        warehouseService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除仓库")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:warehouse:delete')")
    @OperLog(title = "仓库管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        warehouseService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "启用/停用仓库")
    @PutMapping("/{id}/status")
    @PreAuthorize("@ss.hasPerm('basic:warehouse:status')")
    @OperLog(title = "仓库启停", businessType = BusinessType.UPDATE)
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        warehouseService.changeStatus(id, req.getStatus());
        return Result.ok();
    }
}
