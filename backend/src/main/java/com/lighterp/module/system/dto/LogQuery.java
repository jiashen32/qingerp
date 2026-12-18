package com.lighterp.module.system.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LogQuery extends PageQuery {

    private String title;
    private String operName;
    private Integer status;
    private String username;
    private String beginDate;
    private String endDate;
}
