package com.lighterp.module.basic.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class WarehouseVO {

    private Long id;
    private String code;
    private String name;
    private String manager;
    private String phone;
    private String address;
    private Integer isDefault;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;
}
