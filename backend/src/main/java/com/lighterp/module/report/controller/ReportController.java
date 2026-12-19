package com.lighterp.module.report.controller;

import com.alibaba.excel.EasyExcel;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.Result;
import com.lighterp.common.enums.BusinessType;
import com.lighterp.module.report.dto.ReceivableQuery;
import com.lighterp.module.report.dto.ReportQuery;
import com.lighterp.module.report.service.ReportExportService;
import com.lighterp.module.report.service.ReportService;
import com.lighterp.module.report.vo.BriefVO;
import com.lighterp.module.report.vo.DashboardVO;
import com.lighterp.module.report.vo.NamedAmountVO;
import com.lighterp.module.report.vo.ProfitRowVO;
import com.lighterp.module.report.vo.ReceivableDetailRowVO;
import com.lighterp.module.report.vo.ReceivablePage;
import com.lighterp.module.report.vo.StockSummaryPage;
import com.lighterp.security.OperLog;
import com.lighterp.security.PermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 报表与看板接口：经营看板、进销存汇总、销售/采购/毛利报表、应收应付及明细、导出、小程序简报。
 * 权限码 report:*；导出仅校验 report:export，按 report 参数出数（见账本 Task 9 Ruling）。
 */
@Tag(name = "报表中心")
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final ReportExportService reportExportService;
    private final PermissionService permissionService;

    @Operation(summary = "经营看板")
    @GetMapping("/dashboard")
    @PreAuthorize("@ss.hasPerm('report:dashboard:view')")
    public Result<DashboardVO> dashboard() {
        return Result.ok(reportService.dashboard());
    }

    @Operation(summary = "小程序经营简报")
    @GetMapping("/brief")
    @PreAuthorize("@ss.hasPerm('report:dashboard:view')")
    public Result<BriefVO> brief() {
        return Result.ok(reportService.brief());
    }

    @Operation(summary = "进销存汇总")
    @GetMapping("/stock-summary")
    @PreAuthorize("@ss.hasPerm('report:stock:view')")
    public Result<StockSummaryPage> stockSummary(ReportQuery q) {
        return Result.ok(reportService.stockSummary(q));
    }

    @Operation(summary = "销售报表（groupBy=product/customer/salesperson/day）")
    @GetMapping("/sales")
    @PreAuthorize("@ss.hasPerm('report:sales:view')")
    public Result<List<NamedAmountVO>> sales(ReportQuery q) {
        return Result.ok(reportService.sales(q));
    }

    @Operation(summary = "采购报表（groupBy=product/supplier/day）")
    @GetMapping("/purchase")
    @PreAuthorize("@ss.hasPerm('report:purchase:view')")
    public Result<List<NamedAmountVO>> purchase(ReportQuery q) {
        return Result.ok(reportService.purchase(q));
    }

    @Operation(summary = "毛利报表（groupBy=product/customer/day）")
    @GetMapping("/profit")
    @PreAuthorize("@ss.hasPerm('report:profit:view')")
    public Result<List<ProfitRowVO>> profit(ReportQuery q) {
        return Result.ok(reportService.profit(q));
    }

    @Operation(summary = "应收/应付汇总")
    @GetMapping("/receivable")
    @PreAuthorize("@ss.hasPerm('report:receivable:view')")
    public Result<ReceivablePage> receivable(ReceivableQuery q) {
        return Result.ok(reportService.receivable(q));
    }

    @Operation(summary = "客户应收明细")
    @GetMapping("/receivable/customer/{id}/details")
    @PreAuthorize("@ss.hasPerm('report:receivable:view')")
    public Result<List<ReceivableDetailRowVO>> customerDetails(@PathVariable Long id) {
        return Result.ok(reportService.receivableDetail("customer", id));
    }

    @Operation(summary = "供应商应付明细")
    @GetMapping("/receivable/supplier/{id}/details")
    @PreAuthorize("@ss.hasPerm('report:receivable:view')")
    public Result<List<ReceivableDetailRowVO>> supplierDetails(@PathVariable Long id) {
        return Result.ok(reportService.receivableDetail("supplier", id));
    }

    @Operation(summary = "导出报表（Excel）")
    @GetMapping("/export")
    @PreAuthorize("@ss.hasPerm('report:export')")
    @OperLog(title = "报表导出", businessType = BusinessType.EXPORT)
    public void export(@org.springframework.web.bind.annotation.RequestParam("report") String report,
                       ReportQuery q, HttpServletResponse response) throws IOException {
        requireReportViewPerm(report);
        List<?> rows = reportExportService.rows(report, q);
        String filename = reportExportService.filename(report);
        writeXlsx(response, filename, rows);
    }

    /**
     * 导出前置校验：除类方法上的 report:export 外，还必须拥有该报表类型的查看权限，
     * 避免仅被授予导出权限的角色越权导出其不可见的报表数据（如采购员导出销售/毛利报表）。
     */
    private void requireReportViewPerm(String report) {
        String perm = switch (report == null ? "" : report) {
            case "sales" -> "report:sales:view";
            case "purchase" -> "report:purchase:view";
            case "profit" -> "report:profit:view";
            case "stock-summary" -> "report:stock:view";
            case "receivable" -> "report:receivable:view";
            default -> null;
        };
        // 未知 report 交给 ReportExportService 抛 400（不在此处改变错误语义）
        if (perm != null && !permissionService.hasPerm(perm)) {
            throw new BizException(ErrorCode.FORBIDDEN, "没有导出该报表的权限");
        }
    }

    static void writeXlsx(HttpServletResponse response, String filename, List<?> rows) throws IOException {
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encoded + ".xlsx");
        Class<?> clazz = rows.isEmpty() ? ReportExportService.NamedAmountRow.class : rows.get(0).getClass();
        EasyExcel.write(response.getOutputStream(), clazz).sheet("Sheet1").doWrite(rows);
    }
}
