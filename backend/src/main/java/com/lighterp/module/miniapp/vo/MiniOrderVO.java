package com.lighterp.module.miniapp.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 小程序单据列表行（GET /api/mini/orders）。
 * group 为单据详情路由分组（purchase/purchaseReturn/sales/salesReturn/adjust/check/transfer），
 * bizGroup 为顶部 tab 分组（purchase/sales/stock）。
 */
@Getter
@Setter
public class MiniOrderVO {

    private Long id;
    /** 详情路由分组：purchase / purchaseReturn / sales / salesReturn / adjust / check / transfer */
    private String group;
    /** tab 分组：purchase / sales / stock */
    private String bizGroup;
    /** 单据类型中文名，如 采购入库 / 销售出库 / 采购退货 / 库存盘点 */
    private String typeName;
    /** 单号 */
    private String no;
    /** 往来单位名称（库存单据为仓库/调拨路径） */
    private String partnerName;
    private Long warehouseId;
    private String warehouseName;
    private BigDecimal totalQty;
    private BigDecimal amount;
    private Integer status;
    private String statusName;
    private String remark;
    /** 业务日期 */
    private LocalDate bizDate;
    private LocalDateTime createTime;
}
