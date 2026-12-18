package com.lighterp.module.system.controller;

import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.system.dto.IdListRequest;
import com.lighterp.module.system.dto.RoleSaveRequest;
import com.lighterp.module.system.service.SystemRoleService;
import com.lighterp.module.system.vo.RoleVO;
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

@Tag(name = "系统管理-角色")
@RestController
@RequestMapping("/api/system/roles")
@RequiredArgsConstructor
public class SystemRoleController {

    private final SystemRoleService roleService;

    @Operation(summary = "角色列表（全部）")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('system:role:list')")
    public Result<List<RoleVO>> list() {
        return Result.ok(roleService.list());
    }

    @Operation(summary = "角色详情（含 menuIds）")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:role:list')")
    public Result<RoleVO> detail(@PathVariable Long id) {
        return Result.ok(roleService.detail(id));
    }

    @Operation(summary = "新增角色")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('system:role:add')")
    @OperLog(title = "系统角色", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody RoleSaveRequest req) {
        return Result.ok(roleService.create(req));
    }

    @Operation(summary = "修改角色")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:role:edit')")
    @OperLog(title = "系统角色", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest req) {
        roleService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除角色")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:role:delete')")
    @OperLog(title = "系统角色", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "查询角色菜单ID")
    @GetMapping("/{id}/menus")
    @PreAuthorize("@ss.hasPerm('system:role:list')")
    public Result<List<Long>> menus(@PathVariable Long id) {
        return Result.ok(roleService.menuIds(id));
    }

    @Operation(summary = "分配角色菜单权限")
    @PutMapping("/{id}/menus")
    @PreAuthorize("@ss.hasPerm('system:role:menu')")
    @OperLog(title = "分配角色权限", businessType = BusinessType.UPDATE)
    public Result<Void> assignMenus(@PathVariable Long id, @RequestBody IdListRequest req) {
        roleService.assignMenus(id, req.getIds());
        return Result.ok();
    }
}
