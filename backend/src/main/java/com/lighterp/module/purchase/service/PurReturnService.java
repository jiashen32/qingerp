package com.lighterp.module.purchase.service;

import com.lighterp.common.PageResult;
import com.lighterp.module.purchase.dto.PurReturnQuery;
import com.lighterp.module.purchase.dto.ReturnSaveRequest;
import com.lighterp.module.purchase.vo.PurReturnDetailVO;
import com.lighterp.module.purchase.vo.PurReturnVO;

/**
 * 采购退货单服务：须关联已生效采购入库单；审核出库（按当前均价计成本）、作废回补（按原成本）。
 * 约定 §6、§7；设计 §5.3、§5.10。
 */
public interface PurReturnService {

    PageResult<PurReturnVO> page(PurReturnQuery q);

    PurReturnDetailVO detail(Long id);

    Long create(ReturnSaveRequest req);

    void update(Long id, ReturnSaveRequest req);

    void delete(Long id);

    void audit(Long id);

    void voidOrder(Long id);
}
