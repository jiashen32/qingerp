package com.lighterp.module.report.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.module.report.vo.DashboardTopVO;
import com.lighterp.module.report.vo.NamedAmountVO;
import com.lighterp.module.report.vo.ProfitRowVO;
import com.lighterp.module.report.vo.ReceivableDetailRowVO;
import com.lighterp.module.report.vo.ReceivableVO;
import com.lighterp.module.report.vo.RecentOrderVO;
import com.lighterp.module.report.vo.StockSummaryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 报表 SQL Mapper（手写 XML：resources/mapper/report/ReportMapper.xml）。
 * 统计口径见设计 §6.6：仅纳入已生效单据，日期按业务日期。
 */
@Mapper
public interface ReportMapper {

    /** 销售报表：groupBy ∈ product / customer / salesperson / day，净额 = 出库 − 退货 */
    List<NamedAmountVO> selectSalesReport(@Param("groupBy") String groupBy,
                                          @Param("beginDate") LocalDate beginDate,
                                          @Param("endDate") LocalDate endDate);

    /** 采购报表：groupBy ∈ product / supplier / day，净额 = 入库 − 退货 */
    List<NamedAmountVO> selectPurchaseReport(@Param("groupBy") String groupBy,
                                             @Param("beginDate") LocalDate beginDate,
                                             @Param("endDate") LocalDate endDate);

    /** 毛利报表：groupBy ∈ product / customer / day，返回净销售额与净成本 */
    List<ProfitRowVO> selectProfitReport(@Param("groupBy") String groupBy,
                                         @Param("beginDate") LocalDate beginDate,
                                         @Param("endDate") LocalDate endDate);

    /** 进销存汇总分页（仓库 × 商品） */
    IPage<StockSummaryVO> selectStockSummaryPage(Page<StockSummaryVO> page,
                                                 @Param("beginDate") LocalDate beginDate,
                                                 @Param("endDate") LocalDate endDate,
                                                 @Param("warehouseId") Long warehouseId,
                                                 @Param("keyword") String keyword);

    /** 进销存汇总全量列表（导出用） */
    List<StockSummaryVO> selectStockSummaryList(@Param("beginDate") LocalDate beginDate,
                                                @Param("endDate") LocalDate endDate,
                                                @Param("warehouseId") Long warehouseId,
                                                @Param("keyword") String keyword);

    /** 进销存汇总合计行 */
    StockSummaryVO selectStockSummarySummary(@Param("beginDate") LocalDate beginDate,
                                             @Param("endDate") LocalDate endDate,
                                             @Param("warehouseId") Long warehouseId,
                                             @Param("keyword") String keyword);

    /** 客户应收汇总 */
    List<ReceivableVO> selectCustomerReceivables(@Param("keyword") String keyword);

    /** 供应商应付汇总 */
    List<ReceivableVO> selectSupplierReceivables(@Param("keyword") String keyword);

    /** 指定区间已生效销售出库金额合计 */
    BigDecimal sumSalesOrders(@Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /** 指定区间已生效销售退货金额合计 */
    BigDecimal sumSalesReturns(@Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /** 指定区间已生效采购入库金额合计 */
    BigDecimal sumPurchaseOrders(@Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /** 指定区间已生效采购退货金额合计 */
    BigDecimal sumPurchaseReturns(@Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /** 指定区间已生效销售出库明细成本合计 */
    BigDecimal sumSalesCost(@Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /** 指定区间已生效销售退货明细成本合计 */
    BigDecimal sumSalesReturnCost(@Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /** 实时库存总值 = Σ quantity × avg_cost */
    BigDecimal sumStockValue();

    /** 指定区间按业务日期的已生效销售出库金额（name = yyyy-MM-dd） */
    List<NamedAmountVO> selectSalesByDay(@Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /** 指定区间按业务日期的已生效采购入库金额（name = yyyy-MM-dd） */
    List<NamedAmountVO> selectPurchaseByDay(@Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);

    /** 指定区间已生效销售出库明细按商品汇总金额降序 Top N */
    List<DashboardTopVO> selectTopProducts(@Param("beginDate") LocalDate beginDate,
                                           @Param("endDate") LocalDate endDate, @Param("limit") int limit);

    /** 最近单据：采购入库 + 销售出库合并（含草稿），按创建时间降序 Top N */
    List<RecentOrderVO> selectRecentOrders(@Param("limit") int limit);

    /** 客户应收明细：已生效销售出库单 */
    List<ReceivableDetailRowVO> selectCustomerSalesOrders(@Param("partnerId") Long partnerId);

    /** 客户应收明细：已生效销售退货单 */
    List<ReceivableDetailRowVO> selectCustomerSalesReturns(@Param("partnerId") Long partnerId);

    /** 客户应收明细：收款记录 */
    List<ReceivableDetailRowVO> selectCustomerReceipts(@Param("partnerId") Long partnerId);

    /** 供应商应付明细：已生效采购入库单 */
    List<ReceivableDetailRowVO> selectSupplierPurchaseOrders(@Param("partnerId") Long partnerId);

    /** 供应商应付明细：已生效采购退货单 */
    List<ReceivableDetailRowVO> selectSupplierPurchaseReturns(@Param("partnerId") Long partnerId);

    /** 供应商应付明细：付款记录 */
    List<ReceivableDetailRowVO> selectSupplierPayments(@Param("partnerId") Long partnerId);
}
