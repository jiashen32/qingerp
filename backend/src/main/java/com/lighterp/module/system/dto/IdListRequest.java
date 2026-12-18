package com.lighterp.module.system.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class IdListRequest {

    @NotEmpty(message = "列表不能为空")
    private List<Long> ids;
}
