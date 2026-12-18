package com.lighterp.module.purchase.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PurReturnQuery extends PageQuery {

    private Integer status;
    private Long supplierId;
    private Long sourceOrderId;
    private String keyword;
    private String beginDate;
    private String endDate;
}
