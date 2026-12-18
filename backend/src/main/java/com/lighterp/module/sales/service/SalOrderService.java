package com.lighterp.module.sales.service;

import com.lighterp.common.PageResult;
import com.lighterp.module.finance.dto.PaymentRequest;
import com.lighterp.module.sales.dto.SalOrderQuery;
import com.lighterp.module.sales.dto.SalOrderSaveRequest;
import com.lighterp.module.sales.vo.SalOrderDetailVO;
import com.lighterp.module.sales.vo.SalOrderVO;

import java.util.List;

/**
 * 销售出库单服务（草稿 → 审核出库并回填成本 → 作废冲销）、收款、可退明细。
 * 约定 §6、§7；设计 §5.4、§5.10。
 */
public interface SalOrderService {

    PageResult<SalOrderVO> page(SalOrderQuery q);

    SalOrderDetailVO detail(Long id);

    Long create(SalOrderSaveRequest req);

    void update(Long id, SalOrderSaveRequest req);

    void delete(Long id);

    /** 审核出库：stockOut 并按均价回填明细 cost_price/cost_amount；状态 → 1 */
    void audit(Long id);

    /** 作废：按原出库成本反向入库；已收 > 0 或存在未作废退货单时拒绝 */
    void voidOrder(Long id);

    /** 可退明细：原数量、已退数量（仅已生效退货单）、可退数量 */
    List<com.lighterp.module.purchase.vo.ReturnableItemVO> returnableItems(Long orderId);

    /** 收款登记，返回收付款记录 ID */
    Long receipt(Long orderId, PaymentRequest req);

    /** 小程序移动开单：同一事务内建草稿并审核，返回单据 ID */
    Long createAndAuditOrder(SalOrderSaveRequest req);
}
