package com.lighterp.module.inventory.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DocQuery extends PageQuery {

    private Long warehouseId;
    private Integer status;
    private String keyword;
    private String beginDate;
    private String endDate;
}
