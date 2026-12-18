package com.lighterp.module.report.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * 进销存汇总分页结果：list 为当前页，summary 为全部筛选结果的合计行。
 */
@Getter
@Setter
public class StockSummaryPage {

    private List<StockSummaryVO> list = new ArrayList<>();
    private long total;
    private int pageNum;
    private int pageSize;
    private StockSummaryVO summary = new StockSummaryVO();
}
