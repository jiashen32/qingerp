package com.lighterp.module.miniapp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lighterp.module.inventory.service.WarningService;
import com.lighterp.module.miniapp.vo.MiniHomeVO;
import com.lighterp.module.purchase.entity.PurOrder;
import com.lighterp.module.purchase.mapper.PurOrderMapper;
import com.lighterp.module.report.mapper.ReportMapper;
import com.lighterp.module.report.vo.NamedAmountVO;
import com.lighterp.module.report.vo.WeekTrendVO;
import com.lighterp.module.sales.entity.SalOrder;
import com.lighterp.module.sales.mapper.SalOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 小程序工作台首页数据：今日销售额/采购额与笔数、缺货预警数、库存总值、近 7 日销售趋势。
 * 统计口径与经营看板一致（已生效单据、按业务日期），不缓存，始终实时。
 */
@Service
@RequiredArgsConstructor
public class MiniHomeService {

    private static final int WEEK_DAYS = 7;

    private final ReportMapper reportMapper;
    private final WarningService warningService;
    private final SalOrderMapper salOrderMapper;
    private final PurOrderMapper purOrderMapper;
    private final Clock clock;

    /**
     * 工作台首页指标。
     *
     * @return 首页数据
     */
    public MiniHomeVO home() {
        LocalDate today = LocalDate.now(clock);
        MiniHomeVO vo = new MiniHomeVO();
        vo.setTodaySales(scale2(reportMapper.sumSalesOrders(today, today)));
        vo.setTodayPurchase(scale2(reportMapper.sumPurchaseOrders(today, today)));
        vo.setTodaySalesCount(countSalesOrders(today));
        vo.setTodayPurchaseCount(countPurchaseOrders(today));
        vo.setWarningCount(warningService.countWarnings());
        vo.setStockValue(scale2(reportMapper.sumStockValue()));

        // 近 7 日销售趋势（含今天，无数据补 0）
        LocalDate weekStart = today.minusDays(WEEK_DAYS - 1L);
        Map<String, BigDecimal> salesByDay = new HashMap<>();
        for (NamedAmountVO r : reportMapper.selectSalesByDay(weekStart, today)) {
            salesByDay.put(r.getName(), scale2(r.getAmount()));
        }
        List<WeekTrendVO> week = new ArrayList<>();
        for (int i = 0; i < WEEK_DAYS; i++) {
            LocalDate d = weekStart.plusDays(i);
            WeekTrendVO w = new WeekTrendVO();
            w.setDate(d);
            w.setSalesAmount(salesByDay.getOrDefault(d.toString(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)));
            week.add(w);
        }
        vo.setWeekTrend(week);
        return vo;
    }

    private long countSalesOrders(LocalDate day) {
        Long n = salOrderMapper.selectCount(new LambdaQueryWrapper<SalOrder>()
                .eq(SalOrder::getStatus, 1).eq(SalOrder::getOrderDate, day));
        return n == null ? 0L : n;
    }

    private long countPurchaseOrders(LocalDate day) {
        Long n = purOrderMapper.selectCount(new LambdaQueryWrapper<PurOrder>()
                .eq(PurOrder::getStatus, 1).eq(PurOrder::getOrderDate, day));
        return n == null ? 0L : n;
    }

    private static BigDecimal scale2(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }
}
