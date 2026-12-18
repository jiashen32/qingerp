package com.lighterp.module.inventory.service;

import com.lighterp.common.PageResult;
import com.lighterp.module.inventory.dto.WarningQuery;
import com.lighterp.module.inventory.vo.WarningVO;

/**
 * 库存预警服务：缺货（quantity < min_stock）与积压（quantity > max_stock）分页及缺货数量统计。
 * 约定 §6、§7；设计 §5.8。
 */
public interface WarningService {

    /** 预警分页：type=low/high/all，可按仓库、关键字筛选 */
    PageResult<WarningVO> page(WarningQuery q);

    /** 缺货预警数量（仅 low，供看板/简报使用） */
    long countWarnings();
}
