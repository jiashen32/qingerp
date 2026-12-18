package com.lighterp.module.inventory.service;

import com.lighterp.common.PageResult;
import com.lighterp.module.inventory.dto.WarningQuery;
import com.lighterp.module.inventory.vo.WarningVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 库存预警服务实现：复用 {@link StockQueryService} 的预警分页与缺货计数查询。
 */
@Service
@RequiredArgsConstructor
public class WarningServiceImpl implements WarningService {

    private final StockQueryService stockQueryService;

    @Override
    public PageResult<WarningVO> page(WarningQuery q) {
        return stockQueryService.warningPage(q);
    }

    @Override
    public long countWarnings() {
        return stockQueryService.countLowWarnings();
    }
}
