package com.lighterp.module.finance.service;

import com.lighterp.common.PageResult;
import com.lighterp.module.finance.dto.PaymentQuery;
import com.lighterp.module.finance.dto.PaymentRequest;
import com.lighterp.module.finance.vo.PaymentVO;

import java.util.List;

/**
 * 收付款服务：采购付款、销售收款登记；收付款记录分页/详情（按角色强制过滤数据范围）。
 * 约定 §6、§7；设计 §4.4、§5.9。
 */
public interface FinancePaymentService {

    /** 采购付款登记：更新 pur_order.paid_amount 并写 fin_payment(type=2) */
    Long createPurchasePayment(Long orderId, PaymentRequest req);

    /** 销售收款登记：更新 sal_order.received_amount 并写 fin_payment(type=1) */
    Long createSalesReceipt(Long orderId, PaymentRequest req);

    /** 收付款记录分页（SALES 仅收款、PURCHASER 仅付款，其余角色全部） */
    PageResult<PaymentVO> page(PaymentQuery q);

    /** 收付款记录详情（越权类型 → 403） */
    PaymentVO detail(Long id);

    /** 某单据的收付款记录列表（详情页展示用） */
    List<PaymentVO> listBySourceOrder(Integer type, Long sourceOrderId);
}
