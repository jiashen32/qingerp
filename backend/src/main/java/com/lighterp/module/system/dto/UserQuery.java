package com.lighterp.module.system.dto;

import com.lighterp.common.PageQuery;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserQuery extends PageQuery {

    private String keyword;
    private Integer status;
    private Long roleId;
}
