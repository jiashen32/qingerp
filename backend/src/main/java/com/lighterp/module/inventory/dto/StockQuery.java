package com.lighterp.module.inventory.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StockQuery extends PageQuery {

    private Long warehouseId;
    private String keyword;
    /** 仅查预警：low / high / 空=全部 */
    private String warnType;
}
