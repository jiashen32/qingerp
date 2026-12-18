package com.lighterp.module.system.controller;

import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.system.dto.MenuSaveRequest;
import com.lighterp.module.system.service.SystemMenuService;
import com.lighterp.module.system.vo.MenuVO;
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

@Tag(name = "系统管理-菜单")
@RestController
@RequestMapping("/api/system/menus")
@RequiredArgsConstructor
public class SystemMenuController {

    private final SystemMenuService menuService;

    @Operation(summary = "菜单树（全部）")
    @GetMapping("/tree")
    @PreAuthorize("@ss.hasPerm('system:menu:list')")
    public Result<List<MenuVO>> tree() {
        return Result.ok(menuService.tree());
    }

    @Operation(summary = "菜单详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:menu:list')")
    public Result<MenuVO> detail(@PathVariable Long id) {
        return Result.ok(menuService.detail(id));
    }

    @Operation(summary = "新增菜单")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('system:menu:add')")
    @OperLog(title = "系统菜单", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody MenuSaveRequest req) {
        return Result.ok(menuService.create(req));
    }

    @Operation(summary = "修改菜单")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:menu:edit')")
    @OperLog(title = "系统菜单", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody MenuSaveRequest req) {
        menuService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除菜单")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:menu:delete')")
    @OperLog(title = "系统菜单", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        menuService.delete(id);
        return Result.ok();
    }
}
