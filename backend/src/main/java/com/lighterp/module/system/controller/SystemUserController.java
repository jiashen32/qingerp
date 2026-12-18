package com.lighterp.module.system.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.system.dto.IdListRequest;
import com.lighterp.module.system.dto.StatusRequest;
import com.lighterp.module.system.dto.UserQuery;
import com.lighterp.module.system.dto.UserSaveRequest;
import com.lighterp.module.system.service.SystemUserService;
import com.lighterp.module.system.vo.UserVO;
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

@Tag(name = "系统管理-用户")
@RestController
@RequestMapping("/api/system/users")
@RequiredArgsConstructor
public class SystemUserController {

    private final SystemUserService userService;

    @Operation(summary = "用户分页列表")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('system:user:list')")
    public Result<PageResult<UserVO>> page(UserQuery q) {
        return Result.ok(userService.page(q));
    }

    @Operation(summary = "用户详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:user:list')")
    public Result<UserVO> detail(@PathVariable Long id) {
        return Result.ok(userService.detail(id));
    }

    @Operation(summary = "新增用户")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('system:user:add')")
    @OperLog(title = "系统用户", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody UserSaveRequest req) {
        return Result.ok(userService.create(req));
    }

    @Operation(summary = "修改用户")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:user:edit')")
    @OperLog(title = "系统用户", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody UserSaveRequest req) {
        userService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除用户")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('system:user:delete')")
    @OperLog(title = "系统用户", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "重置密码为 123456")
    @PutMapping("/{id}/reset-password")
    @PreAuthorize("@ss.hasPerm('system:user:resetPwd')")
    @OperLog(title = "重置用户密码", businessType = BusinessType.UPDATE)
    public Result<Void> resetPassword(@PathVariable Long id) {
        userService.resetPassword(id);
        return Result.ok();
    }

    @Operation(summary = "启用/停用用户")
    @PutMapping("/{id}/status")
    @PreAuthorize("@ss.hasPerm('system:user:status')")
    @OperLog(title = "用户启停", businessType = BusinessType.UPDATE)
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        userService.changeStatus(id, req.getStatus());
        return Result.ok();
    }

    @Operation(summary = "分配角色")
    @PutMapping("/{id}/roles")
    @PreAuthorize("@ss.hasPerm('system:user:role')")
    @OperLog(title = "分配用户角色", businessType = BusinessType.UPDATE)
    public Result<Void> assignRoles(@PathVariable Long id, @Valid @RequestBody IdListRequest req) {
        userService.assignRoles(id, req.getIds());
        return Result.ok();
    }
}
