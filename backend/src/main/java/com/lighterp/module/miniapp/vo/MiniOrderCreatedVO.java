package com.lighterp.module.miniapp.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 小程序扫码入库 / 扫码出库 / 移动开单成功后的返回：单据 ID、单号与类型。
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MiniOrderCreatedVO {

    /** 单据 ID */
    private Long id;
    /** 单据号（CG 采购入库 / XS 销售出库） */
    private String orderNo;
    /** 单据分组：purchase / sales */
    private String type;
}
