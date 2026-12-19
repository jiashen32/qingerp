package com.lighterp.module.miniapp.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.BizException;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.miniapp.dto.MiniSaleOrderRequest;
import com.lighterp.module.miniapp.dto.MiniScanInRequest;
import com.lighterp.module.miniapp.mapper.MiniOrderMapper;
import com.lighterp.module.miniapp.service.MiniOrderFacade;
import com.lighterp.module.miniapp.vo.MiniOrderCreatedVO;
import com.lighterp.module.miniapp.vo.MiniOrderVO;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/**
 * 小程序单据接口：扫码入库/出库、单据列表（按分组聚合分页）、详情、作废。
 * 权限点：scan/in、scan/out → mini:stock:scan；列表/详情 → mini:order:view；作废 → mini:order:void。
 */
@Tag(name = "小程序-单据")
@RestController
@RequestMapping("/api/mini")
@RequiredArgsConstructor
public class MiniOrderController {

    private static final Set<String> BIZ_GROUPS = Set.of("purchase", "sales", "stock");

    private final MiniOrderFacade miniOrderFacade;
    private final MiniOrderMapper miniOrderMapper;

    @Operation(summary = "扫码入库（生成采购入库单并立即审核）")
    @PostMapping("/scan/in")
    @PreAuthorize("@ss.hasPerm('mini:stock:scan')")
    @OperLog(title = "小程序扫码入库", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<MiniOrderCreatedVO> scanIn(@Valid @RequestBody MiniScanInRequest req) {
        return Result.ok(miniOrderFacade.scanIn(req));
    }

    @Operation(summary = "扫码出库（生成销售出库单并立即审核）")
    @PostMapping("/scan/out")
    @PreAuthorize("@ss.hasPerm('mini:stock:scan')")
    @OperLog(title = "小程序扫码出库", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 2000)
    public Result<MiniOrderCreatedVO> scanOut(@Valid @RequestBody MiniSaleOrderRequest req) {
        return Result.ok(miniOrderFacade.scanOut(req));
    }

    @Operation(summary = "单据分页（bizGroup=purchase/sales/stock，status 可选）")
    @GetMapping("/orders")
    @PreAuthorize("@ss.hasPerm('mini:order:view')")
    public Result<PageResult<MiniOrderVO>> orders(@RequestParam(required = false) String bizGroup,
                                                  @RequestParam(required = false) Integer status,
                                                  @RequestParam(required = false) Integer pageNum,
                                                  @RequestParam(required = false) Integer pageSize) {
        String group = bizGroup == null ? "purchase" : bizGroup.trim().toLowerCase();
        if (!BIZ_GROUPS.contains(group)) {
            throw new BizException("未知单据分组");
        }
        Page<MiniOrderVO> page = PageUtil.of(pageNum, pageSize);
        IPage<MiniOrderVO> p = miniOrderMapper.selectOrderPage(page, group, status);
        return Result.ok(PageResult.of(p));
    }

    @Operation(summary = "单据详情（group=purchase/purchaseReturn/sales/salesReturn/adjust/check/transfer）")
    @GetMapping("/orders/{group}/{id}")
    @PreAuthorize("@ss.hasPerm('mini:order:view')")
    public Result<Object> orderDetail(@PathVariable String group, @PathVariable Long id) {
        return Result.ok(miniOrderFacade.orderDetail(group, id));
    }

    @Operation(summary = "单据作废（盘点单不支持作废，返回 400）")
    @PostMapping("/orders/{group}/{id}/void")
    @PreAuthorize("@ss.hasPerm('mini:order:void')")
    @OperLog(title = "小程序单据作废", businessType = BusinessType.VOID)
    @RepeatSubmit(interval = 2000)
    public Result<Void> voidOrder(@PathVariable String group, @PathVariable Long id) {
        miniOrderFacade.voidOrder(group, id);
        return Result.ok();
    }
}
