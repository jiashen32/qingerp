package com.lighterp.module.inventory.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WarningQuery {

    /** low / high / all(默认) */
    private String type = "all";
    private Long warehouseId;
    private String keyword;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
