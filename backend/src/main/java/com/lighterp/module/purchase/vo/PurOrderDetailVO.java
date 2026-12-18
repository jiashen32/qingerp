package com.lighterp.module.purchase.vo;

import com.lighterp.module.finance.vo.PaymentVO;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 采购入库单详情：单头 + 明细 + 付款记录。
 */
@Getter
@Setter
public class PurOrderDetailVO extends PurOrderVO {

    private List<Item> items = new ArrayList<>();
    private List<PaymentVO> payments = new ArrayList<>();

    @Getter
    @Setter
    public static class Item {
        private Long id;
        private Long productId;
        private String skuNo;
        private String productName;
        private String spec;
        private String unit;
        private BigDecimal qty;
        private BigDecimal price;
        private BigDecimal amount;
        /** 已退数量（仅统计已生效退货单） */
        private BigDecimal returnedQty;
        /** 可退数量 = 原数量 − 已退数量 */
        private BigDecimal returnableQty;
        private String remark;
    }
}
