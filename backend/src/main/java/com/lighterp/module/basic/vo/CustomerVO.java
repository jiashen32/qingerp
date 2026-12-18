package com.lighterp.module.basic.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class CustomerVO {

    private Long id;
    private String code;
    private String name;
    private String contact;
    private String phone;
    private String address;
    private BigDecimal creditLimit;
    private BigDecimal initReceivable;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;
}
