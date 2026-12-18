package com.lighterp.module.system.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class RoleVO {

    private Long id;
    private String roleName;
    private String roleCode;
    private Integer sort;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;
    private List<Long> menuIds;
}
