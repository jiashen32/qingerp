package com.lighterp.module.inventory.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.inventory.dto.CheckCreateRequest;
import com.lighterp.module.inventory.dto.CheckItemsRequest;
import com.lighterp.module.inventory.dto.DocQuery;
import com.lighterp.module.inventory.service.CheckService;
import com.lighterp.module.inventory.vo.CheckVO;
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

/**
 * 库存盘点单接口：创建快照、录入实盘、审核、删除草稿；已审核不可作废（设计 §5.7）。
 * 权限码 inventory:check:*。
 */
@Tag(name = "库存管理-库存盘点")
@RestController
@RequestMapping("/api/inventory/checks")
@RequiredArgsConstructor
public class InvCheckController {

    private final CheckService checkService;

    @Operation(summary = "库存盘点单分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('inventory:check:list')")
    public Result<PageResult<CheckVO>> page(DocQuery q) {
        return Result.ok(checkService.page(q));
    }

    @Operation(summary = "库存盘点单详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:check:query')")
    public Result<CheckVO> detail(@PathVariable Long id) {
        return Result.ok(checkService.detail(id));
    }

    @Operation(summary = "新建库存盘点单（按当前库存生成账面快照）")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('inventory:check:add')")
    @OperLog(title = "库存盘点", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody CheckCreateRequest req) {
        return Result.ok(checkService.create(req));
    }

    @Operation(summary = "批量保存实盘数量")
    @PutMapping("/{id}/items")
    @PreAuthorize("@ss.hasPerm('inventory:check:edit')")
    @OperLog(title = "库存盘点", businessType = BusinessType.UPDATE)
    public Result<Void> saveItems(@PathVariable Long id, @Valid @RequestBody CheckItemsRequest req) {
        checkService.saveItems(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除盘点单（草稿）")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('inventory:check:delete')")
    @OperLog(title = "库存盘点", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        checkService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "审核盘点单（按实时库存重算差异并写盘盈/盘亏流水）")
    @PostMapping("/{id}/audit")
    @PreAuthorize("@ss.hasPerm('inventory:check:audit')")
    @OperLog(title = "库存盘点", businessType = BusinessType.AUDIT)
    @RepeatSubmit(interval = 2000)
    public Result<Void> audit(@PathVariable Long id) {
        checkService.audit(id);
        return Result.ok();
    }

    @Operation(summary = "作废盘点单（业务规则：盘点单不支持作废，固定返回 400）")
    @PostMapping("/{id}/void")
    @PreAuthorize("@ss.hasPerm('inventory:check:audit')")
    @OperLog(title = "库存盘点", businessType = BusinessType.VOID)
    public Result<Void> voidOrder(@PathVariable Long id) {
        checkService.voidOrder(id);
        return Result.ok();
    }
}
