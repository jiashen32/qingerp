package com.lighterp.module.miniapp.vo;

import com.lighterp.module.report.vo.WeekTrendVO;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 小程序工作台首页数据（GET /api/mini/home）：今日/库存指标与 7 日销售趋势。
 */
@Getter
@Setter
public class MiniHomeVO {

    /** 今日销售额（已生效出库单金额合计） */
    private BigDecimal todaySales;
    /** 今日采购额（已生效入库单金额合计） */
    private BigDecimal todayPurchase;
    /** 今日销售出库单笔数 */
    private Long todaySalesCount;
    /** 今日采购入库单笔数 */
    private Long todayPurchaseCount;
    /** 缺货预警数量 */
    private Long warningCount;
    /** 库存总值 */
    private BigDecimal stockValue;
    /** 近 7 日销售趋势（含今天，补 0） */
    private List<WeekTrendVO> weekTrend = new ArrayList<>();
}
