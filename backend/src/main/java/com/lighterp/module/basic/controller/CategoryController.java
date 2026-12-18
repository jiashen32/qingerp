package com.lighterp.module.basic.controller;

import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.basic.dto.CategorySaveRequest;
import com.lighterp.module.basic.service.CategoryService;
import com.lighterp.module.basic.vo.CategoryVO;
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

@Tag(name = "基础资料-商品分类")
@RestController
@RequestMapping("/api/basic/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "分类树")
    @GetMapping("/tree")
    @PreAuthorize("@ss.hasPerm('basic:category:list')")
    public Result<List<CategoryVO>> tree() {
        return Result.ok(categoryService.tree());
    }

    @Operation(summary = "分类详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:category:list')")
    public Result<CategoryVO> detail(@PathVariable Long id) {
        return Result.ok(categoryService.detail(id));
    }

    @Operation(summary = "新增分类")
    @PostMapping
    @PreAuthorize("@ss.hasPerm('basic:category:add')")
    @OperLog(title = "商品分类", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<Long> create(@Valid @RequestBody CategorySaveRequest req) {
        return Result.ok(categoryService.create(req));
    }

    @Operation(summary = "修改分类")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:category:edit')")
    @OperLog(title = "商品分类", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CategorySaveRequest req) {
        categoryService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除分类")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('basic:category:delete')")
    @OperLog(title = "商品分类", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "启用/停用分类")
    @PutMapping("/{id}/status")
    @PreAuthorize("@ss.hasPerm('basic:category:edit')")
    @OperLog(title = "商品分类启停", businessType = BusinessType.UPDATE)
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        categoryService.changeStatus(id, req.getStatus());
        return Result.ok();
    }
}
