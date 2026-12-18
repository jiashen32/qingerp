package com.lighterp.module.report.service;

import com.lighterp.module.report.dto.ReceivableQuery;
import com.lighterp.module.report.dto.ReportQuery;
import com.lighterp.module.report.vo.BriefVO;
import com.lighterp.module.report.vo.DashboardVO;
import com.lighterp.module.report.vo.NamedAmountVO;
import com.lighterp.module.report.vo.ProfitRowVO;
import com.lighterp.module.report.vo.ReceivableDetailRowVO;
import com.lighterp.module.report.vo.ReceivablePage;
import com.lighterp.module.report.vo.StockSummaryPage;

import java.util.List;

/**
 * 报表与看板服务（统计口径见设计 §6.6）。
 */
public interface ReportService {

    /** 经营看板（含 60 秒 Redis 缓存） */
    DashboardVO dashboard();

    /** 进销存汇总（分页 + 合计行） */
    StockSummaryPage stockSummary(ReportQuery q);

    /** 销售报表：groupBy = product / customer / salesperson / day */
    List<NamedAmountVO> sales(ReportQuery q);

    /** 采购报表：groupBy = product / supplier / day */
    List<NamedAmountVO> purchase(ReportQuery q);

    /** 毛利报表：groupBy = product / customer / day */
    List<ProfitRowVO> profit(ReportQuery q);

    /** 应收/应付汇总 */
    ReceivablePage receivable(ReceivableQuery q);

    /** 应收/应付明细（type = customer / supplier） */
    List<ReceivableDetailRowVO> receivableDetail(String type, Long partnerId);

    /** 导出数据：按报表类型返回对应行列表 */
    List<?> exportData(String report, ReportQuery q);

    /** 小程序经营简报（含 60 秒 Redis 缓存） */
    BriefVO brief();
}
