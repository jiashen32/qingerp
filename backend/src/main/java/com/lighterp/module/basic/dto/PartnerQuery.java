package com.lighterp.module.basic.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PartnerQuery extends PageQuery {

    private String keyword;
    private Integer status;
}
