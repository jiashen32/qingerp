package com.lighterp.module.miniapp.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 小程序扫码出库 / 移动开单请求：生成并立即审核销售出库单。
 */
@Getter
@Setter
public class MiniSaleOrderRequest {

    @NotNull(message = "客户不能为空")
    private Long customerId;

    @NotNull(message = "出库仓库不能为空")
    private Long warehouseId;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;

    @Valid
    @NotEmpty(message = "明细不能为空")
    private List<MiniItemRequest> items;
}
