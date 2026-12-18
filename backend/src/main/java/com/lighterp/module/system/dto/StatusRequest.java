package com.lighterp.module.system.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StatusRequest {

    @NotNull(message = "状态不能为空")
    private Integer status;
}
