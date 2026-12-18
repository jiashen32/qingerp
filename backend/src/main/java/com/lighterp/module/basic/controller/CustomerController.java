package com.lighterp.module.basic.controller;

import com.lighterp.common.PageResult;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.basic.dto.PartnerQuery;
import com.lighterp.module.basic.dto.CustomerSaveRequest;
import com.lighterp.module.basic.service.CustomerService;
import com.lighterp.module.basic.vo.CustomerVO;
import com.lighterp.module.basic.vo.OptionVO;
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

@Tag(name = "基础资料-客户")
@RestController
@RequestMapping("/api/basic/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    @Operation(summary = "客户分页")
    @GetMapping
    @PreAuthorize("@ss.hasPerm('basic:customer:list')")
    public Result<PageResult<CustomerVO>> page(PartnerQuery q) {
        return Result.ok(customerService.page(q));
    }

    @Operation(summary = "客户下拉选项（仅启用）")
    @GetMapping("/options")
    @PreAuthorize("@ss.hasPerm('basic:customer:list')")
    public Result<List<OptionVO>> options(@RequestParam(required = false) String keyword) {
        return Result.ok(customerService.options(keyword));
    }

    @Operation(summary = "客户详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:customer:list')")
    public Result<CustomerVO> detail(@PathVariable Long id) {
        return Result.ok(customerService.detail(id));
    }

    @Operation(summary = "新增客户")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('basic:customer:add')")
    @OperLog(title = "客户管理", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody CustomerSaveRequest req) {
        return Result.ok(customerService.create(req));
    }

    @Operation(summary = "修改客户")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:customer:edit')")
    @OperLog(title = "客户管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CustomerSaveRequest req) {
        customerService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除客户")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:customer:delete')")
    @OperLog(title = "客户管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "启用/停用客户")
    @PutMapping("/{id}/status")
    @PreAuthorize("@ss.hasPerm('basic:customer:status')")
    @OperLog(title = "客户启停", businessType = BusinessType.UPDATE)
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        customerService.changeStatus(id, req.getStatus());
        return Result.ok();
    }
}
