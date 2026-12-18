package com.lighterp.module.sales.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SalOrderQuery extends PageQuery {

    private Integer status;
    private Long customerId;
    private Long warehouseId;
    private Long salespersonId;
    private String keyword;
    private String beginDate;
    private String endDate;
}
