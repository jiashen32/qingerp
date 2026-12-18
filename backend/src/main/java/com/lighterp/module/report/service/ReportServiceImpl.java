package com.lighterp.module.report.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.BizException;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.PageUtil;
import com.lighterp.common.RedisService;
import com.lighterp.common.StrUtils;
import com.lighterp.module.basic.entity.BasCustomer;
import com.lighterp.module.basic.entity.BasSupplier;
import com.lighterp.module.basic.mapper.BasCustomerMapper;
import com.lighterp.module.basic.mapper.BasSupplierMapper;
import com.lighterp.module.inventory.service.WarningService;
import com.lighterp.module.report.dto.ReceivableQuery;
import com.lighterp.module.report.dto.ReportQuery;
import com.lighterp.module.report.mapper.ReportMapper;
import com.lighterp.module.report.vo.BriefVO;
import com.lighterp.module.report.vo.DashboardTrendVO;
import com.lighterp.module.report.vo.DashboardVO;
import com.lighterp.module.report.vo.NamedAmountVO;
import com.lighterp.module.report.vo.ProfitRowVO;
import com.lighterp.module.report.vo.ReceivableDetailRowVO;
import com.lighterp.module.report.vo.ReceivablePage;
import com.lighterp.module.report.vo.ReceivableVO;
import com.lighterp.module.report.vo.StockSummaryPage;
import com.lighterp.module.report.vo.StockSummaryVO;
import com.lighterp.module.report.vo.WeekTrendVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 报表与看板服务实现（设计 §6.6 统计口径）。
 * 全部统计仅纳入已生效单据、按单据业务日期；看板/简报带 60 秒 Redis 缓存（单据审核/作废/收付款时由各服务主动删除）。
 */
@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private static final long CACHE_SECONDS = 60;
    private static final int TREND_DAYS = 30;
    private static final int WEEK_DAYS = 7;
    private static final int TOP_LIMIT = 5;
    private static final int TOP3_LIMIT = 3;
    private static final int RECENT_LIMIT = 6;

    private static final Set<String> SALES_GROUPS = Set.of("product", "customer", "salesperson", "day");
    private static final Set<String> PURCHASE_GROUPS = Set.of("product", "supplier", "day");
    private static final Set<String> PROFIT_GROUPS = Set.of("product", "customer", "day");

    private final ReportMapper reportMapper;
    private final WarningService warningService;
    private final RedisService redis;
    private final Clock clock;
    private final BasCustomerMapper customerMapper;
    private final BasSupplierMapper supplierMapper;

    // ---------------- 看板 / 简报 ----------------

    @Override
    public DashboardVO dashboard() {
        DashboardVO cached = redis.getObject(CacheKeys.dashboard(), DashboardVO.class);
        if (cached != null) {
            return cached;
        }
        LocalDate today = today();
        LocalDate monthStart = today.withDayOfMonth(1);
        DashboardVO vo = new DashboardVO();
        // 指标卡
        vo.setTodaySales(scale2(reportMapper.sumSalesOrders(today, today)));
        vo.setTodayPurchase(scale2(reportMapper.sumPurchaseOrders(today, today)));
        Metrics month = monthMetrics(today, monthStart);
        vo.setMonthSales(month.sales());
        vo.setMonthPurchase(month.purchase());
        vo.setMonthProfit(month.profit());
        vo.setStockValue(scale2(reportMapper.sumStockValue()));
        vo.setWarningCount(warningService.countWarnings());
        ReceivableTotals totals = receivableTotals();
        vo.setReceivableTotal(totals.receivable());
        vo.setPayableTotal(totals.payable());
        // 30 日趋势（含今天，补 0）
        vo.setTrend(buildTrend(today.minusDays(TREND_DAYS - 1L), today));
        // Top5 与最近单据
        vo.setTopProducts(reportMapper.selectTopProducts(today.minusDays(TREND_DAYS - 1L), today, TOP_LIMIT));
        vo.setRecentOrders(reportMapper.selectRecentOrders(RECENT_LIMIT));
        try {
            redis.setObject(CacheKeys.dashboard(), vo, CACHE_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException ignored) {
            // Redis 降级：不影响查询结果
        }
        return vo;
    }

    @Override
    public BriefVO brief() {
        BriefVO cached = redis.getObject(CacheKeys.brief(), BriefVO.class);
        if (cached != null) {
            return cached;
        }
        LocalDate today = today();
        LocalDate monthStart = today.withDayOfMonth(1);
        BriefVO vo = new BriefVO();
        vo.setTodaySales(scale2(reportMapper.sumSalesOrders(today, today)));
        vo.setTodayPurchase(scale2(reportMapper.sumPurchaseOrders(today, today)));
        Metrics month = monthMetrics(today, monthStart);
        vo.setMonthSales(month.sales());
        vo.setMonthPurchase(month.purchase());
        vo.setMonthProfit(month.profit());
        vo.setStockValue(scale2(reportMapper.sumStockValue()));
        vo.setWarningCount(warningService.countWarnings());
        ReceivableTotals totals = receivableTotals();
        vo.setReceivableTotal(totals.receivable());
        vo.setPayableTotal(totals.payable());
        // 7 日销售趋势（含今天，补 0）
        LocalDate weekStart = today.minusDays(WEEK_DAYS - 1L);
        Map<String, BigDecimal> salesByDay = toAmountMap(reportMapper.selectSalesByDay(weekStart, today));
        List<WeekTrendVO> week = new ArrayList<>();
        for (int i = 0; i < WEEK_DAYS; i++) {
            LocalDate d = weekStart.plusDays(i);
            WeekTrendVO w = new WeekTrendVO();
            w.setDate(d);
            w.setSalesAmount(salesByDay.getOrDefault(d.toString(), zero2()));
            week.add(w);
        }
        vo.setWeekTrend(week);
        vo.setTopProducts(reportMapper.selectTopProducts(today.minusDays(TREND_DAYS - 1L), today, TOP3_LIMIT));
        try {
            redis.setObject(CacheKeys.brief(), vo, CACHE_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException ignored) {
            // Redis 降级
        }
        return vo;
    }

    private Metrics monthMetrics(LocalDate today, LocalDate monthStart) {
        BigDecimal sales = scale2(nz(reportMapper.sumSalesOrders(monthStart, today))
                .subtract(nz(reportMapper.sumSalesReturns(monthStart, today))));
        BigDecimal purchase = scale2(nz(reportMapper.sumPurchaseOrders(monthStart, today))
                .subtract(nz(reportMapper.sumPurchaseReturns(monthStart, today))));
        BigDecimal cost = nz(reportMapper.sumSalesCost(monthStart, today))
                .subtract(nz(reportMapper.sumSalesReturnCost(monthStart, today)));
        BigDecimal profit = sales.subtract(cost).setScale(2, RoundingMode.HALF_UP);
        return new Metrics(sales, purchase, profit);
    }

    private ReceivableTotals receivableTotals() {
        BigDecimal receivable = BigDecimal.ZERO;
        for (ReceivableVO r : reportMapper.selectCustomerReceivables(null)) {
            if (r.getBalance() != null && r.getBalance().signum() > 0) {
                receivable = receivable.add(r.getBalance());
            }
        }
        BigDecimal payable = BigDecimal.ZERO;
        for (ReceivableVO r : reportMapper.selectSupplierReceivables(null)) {
            if (r.getBalance() != null && r.getBalance().signum() > 0) {
                payable = payable.add(r.getBalance());
            }
        }
        return new ReceivableTotals(scale2(receivable), scale2(payable));
    }

    private List<DashboardTrendVO> buildTrend(LocalDate begin, LocalDate end) {
        Map<String, BigDecimal> sales = toAmountMap(reportMapper.selectSalesByDay(begin, end));
        Map<String, BigDecimal> purchase = toAmountMap(reportMapper.selectPurchaseByDay(begin, end));
        List<DashboardTrendVO> list = new ArrayList<>();
        long days = end.toEpochDay() - begin.toEpochDay() + 1;
        for (long i = 0; i < days; i++) {
            LocalDate d = begin.plusDays(i);
            DashboardTrendVO t = new DashboardTrendVO();
            t.setDate(d);
            t.setSalesAmount(sales.getOrDefault(d.toString(), zero2()));
            t.setPurchaseAmount(purchase.getOrDefault(d.toString(), zero2()));
            list.add(t);
        }
        return list;
    }

    private Map<String, BigDecimal> toAmountMap(List<NamedAmountVO> rows) {
        Map<String, BigDecimal> map = new HashMap<>();
        for (NamedAmountVO r : rows) {
            map.put(r.getName(), scale2(r.getAmount()));
        }
        return map;
    }

    // ---------------- 进销存汇总 ----------------

    @Override
    public StockSummaryPage stockSummary(ReportQuery q) {
        DateRange range = resolveRange(q);
        String kw = StrUtils.like(q.getKeyword());
        Page<StockSummaryVO> page = PageUtil.of(q.getPageNum(), q.getPageSize());
        IPage<StockSummaryVO> p = reportMapper.selectStockSummaryPage(page, range.begin(), range.end(),
                q.getWarehouseId(), kw);
        StockSummaryPage out = new StockSummaryPage();
        out.setList(p.getRecords());
        out.setTotal(p.getTotal());
        out.setPageNum((int) p.getCurrent());
        out.setPageSize((int) p.getSize());
        StockSummaryVO summary = reportMapper.selectStockSummarySummary(range.begin(), range.end(), q.getWarehouseId(), kw);
        out.setSummary(summary == null ? emptySummary() : summary);
        return out;
    }

    private StockSummaryVO emptySummary() {
        StockSummaryVO s = new StockSummaryVO();
        s.setBeginQty(BigDecimal.ZERO.setScale(3));
        s.setBeginAmount(zero2());
        s.setInQty(BigDecimal.ZERO.setScale(3));
        s.setInAmount(zero2());
        s.setOutQty(BigDecimal.ZERO.setScale(3));
        s.setOutAmount(zero2());
        s.setEndQty(BigDecimal.ZERO.setScale(3));
        s.setEndAmount(zero2());
        return s;
    }

    // ---------------- 销售 / 采购 / 毛利 ----------------

    @Override
    public List<NamedAmountVO> sales(ReportQuery q) {
        DateRange range = resolveRange(q);
        String groupBy = resolveGroupBy(q.getGroupBy(), SALES_GROUPS);
        return reportMapper.selectSalesReport(groupBy, range.begin(), range.end());
    }

    @Override
    public List<NamedAmountVO> purchase(ReportQuery q) {
        DateRange range = resolveRange(q);
        String groupBy = resolveGroupBy(q.getGroupBy(), PURCHASE_GROUPS);
        return reportMapper.selectPurchaseReport(groupBy, range.begin(), range.end());
    }

    @Override
    public List<ProfitRowVO> profit(ReportQuery q) {
        DateRange range = resolveRange(q);
        String groupBy = resolveGroupBy(q.getGroupBy(), PROFIT_GROUPS);
        List<ProfitRowVO> rows = reportMapper.selectProfitReport(groupBy, range.begin(), range.end());
        for (ProfitRowVO r : rows) {
            BigDecimal sales = scale2(r.getSalesAmount());
            BigDecimal cost = scale2(r.getCostAmount());
            BigDecimal profit = sales.subtract(cost).setScale(2, RoundingMode.HALF_UP);
            r.setSalesAmount(sales);
            r.setCostAmount(cost);
            r.setProfit(profit);
            // 毛利率 = 毛利 / 净销售额 × 100 保留 1 位；分母 0 → null
            if (sales.signum() == 0) {
                r.setProfitRate(null);
            } else {
                r.setProfitRate(profit.multiply(BigDecimal.valueOf(100))
                        .divide(sales, 1, RoundingMode.HALF_UP));
            }
        }
        return rows;
    }

    // ---------------- 应收应付 ----------------

    @Override
    public ReceivablePage receivable(ReceivableQuery q) {
        String type = q == null ? null : q.getType();
        if (!"customer".equals(type) && !"supplier".equals(type)) {
            throw new BizException("应收应付类型无效（type 仅支持 customer / supplier）");
        }
        String kw = StrUtils.like(q.getKeyword());
        List<ReceivableVO> rows = "customer".equals(type)
                ? reportMapper.selectCustomerReceivables(kw)
                : reportMapper.selectSupplierReceivables(kw);
        BigDecimal total = BigDecimal.ZERO;
        for (ReceivableVO r : rows) {
            total = total.add(nz(r.getBalance()));
        }
        ReceivablePage page = new ReceivablePage();
        page.setList(rows);
        page.setTotalBalance(scale2(total));
        return page;
    }

    @Override
    public List<ReceivableDetailRowVO> receivableDetail(String type, Long partnerId) {
        if (!"customer".equals(type) && !"supplier".equals(type)) {
            throw new BizException("应收应付类型无效（type 仅支持 customer / supplier）");
        }
        boolean customer = "customer".equals(type);
        BigDecimal init;
        if (customer) {
            BasCustomer c = customerMapper.selectById(partnerId);
            if (c == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "客户不存在");
            }
            init = scale2(c.getInitReceivable());
        } else {
            BasSupplier s = supplierMapper.selectById(partnerId);
            if (s == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "供应商不存在");
            }
            init = scale2(s.getInitPayable());
        }
        // 期初行
        List<ReceivableDetailRowVO> rows = new ArrayList<>();
        ReceivableDetailRowVO opening = new ReceivableDetailRowVO();
        opening.setType("期初");
        opening.setAmount(init);
        opening.setBalance(init);
        rows.add(opening);
        // 单据 + 退货 + 收付款 合并排序：业务日期升序，同日按 单据 → 退货 → 收付款
        List<ReceivableDetailRowVO> events = new ArrayList<>();
        if (customer) {
            events.addAll(reportMapper.selectCustomerSalesOrders(partnerId));
            events.addAll(reportMapper.selectCustomerSalesReturns(partnerId));
            events.addAll(reportMapper.selectCustomerReceipts(partnerId));
        } else {
            events.addAll(reportMapper.selectSupplierPurchaseOrders(partnerId));
            events.addAll(reportMapper.selectSupplierPurchaseReturns(partnerId));
            events.addAll(reportMapper.selectSupplierPayments(partnerId));
        }
        events.sort(Comparator.comparing(ReceivableDetailRowVO::getDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(r -> typeOrder(r.getType())));
        BigDecimal running = init;
        for (ReceivableDetailRowVO e : events) {
            BigDecimal amt = scale2(e.getAmount());
            running = running.add(amt).setScale(2, RoundingMode.HALF_UP);
            e.setAmount(amt);
            if (e.getSettled() != null) {
                e.setSettled(scale2(e.getSettled()));
            }
            e.setBalance(running);
            rows.add(e);
        }
        return rows;
    }

    private int typeOrder(String type) {
        if (type == null) {
            return 9;
        }
        if (type.contains("出库") || type.contains("入库")) {
            return 1;
        }
        if (type.contains("退货")) {
            return 2;
        }
        return 3;
    }

    // ---------------- 导出 ----------------

    @Override
    public List<?> exportData(String report, ReportQuery q) {
        if (report == null) {
            throw new BizException("不支持的报表类型: null");
        }
        return switch (report) {
            case "sales" -> sales(q);
            case "purchase" -> purchase(q);
            case "profit" -> profit(q);
            case "stock-summary" -> {
                DateRange range = resolveRange(q);
                yield reportMapper.selectStockSummaryList(range.begin(), range.end(), q.getWarehouseId(),
                        StrUtils.like(q.getKeyword()));
            }
            case "receivable" -> receivable(exportReceivableQuery(q)).getList();
            default -> throw new BizException("不支持的报表类型: " + report);
        };
    }

    /** 导出应收应付时复用 ReportQuery 中的 type / keyword */
    private ReceivableQuery exportReceivableQuery(ReportQuery q) {
        ReceivableQuery rq = new ReceivableQuery();
        rq.setType(q == null ? null : q.getType());
        rq.setKeyword(q == null ? null : q.getKeyword());
        return rq;
    }

    // ---------------- 内部工具 ----------------

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private DateRange resolveRange(ReportQuery q) {
        LocalDate today = today();
        LocalDate begin = parseDate(q == null ? null : q.getBeginDate(), today.withDayOfMonth(1));
        LocalDate end = parseDate(q == null ? null : q.getEndDate(), today);
        if (begin.isAfter(end)) {
            throw new BizException("开始日期不能晚于结束日期");
        }
        return new DateRange(begin, end);
    }

    private LocalDate parseDate(String s, LocalDate defaultVal) {
        if (StrUtils.isBlank(s)) {
            return defaultVal;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (Exception e) {
            throw new BizException("日期格式错误: " + s);
        }
    }

    private String resolveGroupBy(String groupBy, Set<String> allowed) {
        if (StrUtils.isBlank(groupBy)) {
            return "product";
        }
        String g = groupBy.trim();
        if (!allowed.contains(g)) {
            throw new BizException("不支持的分组维度: " + groupBy);
        }
        return g;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal scale2(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal zero2() {
        return BigDecimal.ZERO.setScale(2);
    }

    private record DateRange(LocalDate begin, LocalDate end) {
    }

    private record Metrics(BigDecimal sales, BigDecimal purchase, BigDecimal profit) {
    }

    private record ReceivableTotals(BigDecimal receivable, BigDecimal payable) {
    }
}
