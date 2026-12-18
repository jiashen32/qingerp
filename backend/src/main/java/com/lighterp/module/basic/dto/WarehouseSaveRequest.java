package com.lighterp.module.basic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WarehouseSaveRequest {

    @NotBlank(message = "仓库编码不能为空")
    @Size(max = 50, message = "仓库编码长度不能超过 50")
    private String code;

    @NotBlank(message = "仓库名称不能为空")
    @Size(max = 100, message = "仓库名称长度不能超过 100")
    private String name;

    @Size(max = 50, message = "负责人长度不能超过 50")
    private String manager;

    @Size(max = 20, message = "联系电话长度不能超过 20")
    private String phone;

    @Size(max = 255, message = "地址长度不能超过 255")
    private String address;

    private Integer isDefault;
    private Integer status;
    private String remark;
}
