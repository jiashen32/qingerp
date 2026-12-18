package com.lighterp.module.inventory.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CheckCreateRequest {

    @NotNull(message = "仓库不能为空")
    private Long warehouseId;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;
}
