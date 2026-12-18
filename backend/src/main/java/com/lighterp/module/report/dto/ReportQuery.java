package com.lighterp.module.report.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 报表查询参数：日期区间（含端点，默认本月 1 日 ~ 今天）、分组维度、仓库筛选、关键字。
 */
@Getter
@Setter
public class ReportQuery {

    /** 开始日期 yyyy-MM-dd，空则取本月 1 日 */
    private String beginDate;
    /** 结束日期 yyyy-MM-dd，空则取今天 */
    private String endDate;
    /** 分组维度：product / customer / supplier / salesperson / day */
    private String groupBy;
    private Long warehouseId;
    private String keyword;
    /** 仅导出应收应付时使用：customer / supplier */
    private String type;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
