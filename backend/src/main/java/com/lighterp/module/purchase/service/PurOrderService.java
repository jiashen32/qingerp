package com.lighterp.module.purchase.service;

import com.lighterp.common.PageResult;
import com.lighterp.module.finance.dto.PaymentRequest;
import com.lighterp.module.purchase.dto.PurOrderQuery;
import com.lighterp.module.purchase.dto.PurOrderSaveRequest;
import com.lighterp.module.purchase.vo.PurOrderDetailVO;
import com.lighterp.module.purchase.vo.PurOrderVO;
import com.lighterp.module.purchase.vo.ReturnableItemVO;

import java.util.List;

/**
 * 采购入库单服务：草稿 → 审核入库 → 作废冲销；付款；可退明细。
 * 约定 §6、§7；设计 §5.2、§5.10。
 */
public interface PurOrderService {

    PageResult<PurOrderVO> page(PurOrderQuery q);

    PurOrderDetailVO detail(Long id);

    Long create(PurOrderSaveRequest req);

    void update(Long id, PurOrderSaveRequest req);

    /** 删除草稿（逻辑删除） */
    void delete(Long id);

    /** 审核入库：按 (warehouseId, productId) 升序 stockIn，状态 → 1 */
    void audit(Long id);

    /** 作废：已生效 → 反向出库冲销；已付 > 0 或存在未作废退货单时拒绝 */
    void voidOrder(Long id);

    /** 可退明细：原数量、已退数量（仅已生效退货单）、可退数量 */
    List<ReturnableItemVO> returnableItems(Long orderId);

    /** 付款登记，返回收付款记录 ID */
    Long pay(Long orderId, PaymentRequest req);

    /** 小程序扫码入库：同一事务内建草稿并审核，返回单据 ID */
    Long createAndAuditOrder(PurOrderSaveRequest req);
}
