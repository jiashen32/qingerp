package com.lighterp.module.finance.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaymentQuery extends PageQuery {

    /** 1 收款 / 2 付款 */
    private Integer type;
    private String keyword;
    private String beginDate;
    private String endDate;
}
