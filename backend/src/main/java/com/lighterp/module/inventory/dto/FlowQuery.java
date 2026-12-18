package com.lighterp.module.inventory.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FlowQuery extends PageQuery {

    private Long warehouseId;
    private Long productId;
    private Integer bizType;
    private String beginDate;
    private String endDate;
}
