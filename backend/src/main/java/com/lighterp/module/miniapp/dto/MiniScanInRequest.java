package com.lighterp.module.miniapp.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 小程序扫码入库请求：生成并立即审核采购入库单。
 */
@Getter
@Setter
public class MiniScanInRequest {

    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    @NotNull(message = "入库仓库不能为空")
    private Long warehouseId;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;

    @Valid
    @NotEmpty(message = "明细不能为空")
    private List<MiniItemRequest> items;
}
