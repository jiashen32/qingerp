package com.lighterp.module.miniapp.controller;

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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序盘点接口：列表、新建（按仓库生成账面快照）、详情、录入实盘、审核。
 * 权限点 mini:check:do（WAREHOUSE / ADMIN），由接口层统一把关（CheckService 内部不做权限校验）。
 */
@Tag(name = "小程序-盘点")
@RestController
@RequestMapping("/api/mini/checks")
@RequiredArgsConstructor
@PreAuthorize("@ss.hasPerm('mini:check:do')")
public class MiniCheckController {

    private final CheckService checkService;

    @Operation(summary = "盘点单分页")
    @GetMapping
    public Result<PageResult<CheckVO>> page(DocQuery q) {
        return Result.ok(checkService.page(q));
    }

    @Operation(summary = "新建盘点单（按仓库当前库存生成快照）")
    @PostMapping
    @OperLog(title = "小程序新建盘点", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody CheckCreateRequest req) {
        return Result.ok(checkService.create(req));
    }

    @Operation(summary = "盘点单详情")
    @GetMapping("/{id}")
    public Result<CheckVO> detail(@PathVariable Long id) {
        return Result.ok(checkService.detail(id));
    }

    @Operation(summary = "批量保存实盘数量")
    @PutMapping("/{id}/items")
    @OperLog(title = "小程序录入实盘", businessType = BusinessType.UPDATE)
    public Result<Void> saveItems(@PathVariable Long id, @Valid @RequestBody CheckItemsRequest req) {
        checkService.saveItems(id, req);
        return Result.ok();
    }

    @Operation(summary = "审核盘点单（按实时库存重算差异并调整库存）")
    @PostMapping("/{id}/audit")
    @OperLog(title = "小程序审核盘点", businessType = BusinessType.AUDIT)
    @RepeatSubmit(interval = 2000)
    public Result<Void> audit(@PathVariable Long id) {
        checkService.audit(id);
        return Result.ok();
    }
}
