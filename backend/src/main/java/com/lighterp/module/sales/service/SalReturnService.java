package com.lighterp.module.sales.service;

import com.lighterp.common.PageResult;
import com.lighterp.module.sales.dto.SalReturnQuery;
import com.lighterp.module.sales.dto.SalReturnSaveRequest;
import com.lighterp.module.sales.vo.SalReturnDetailVO;
import com.lighterp.module.sales.vo.SalReturnVO;

/**
 * 销售退货单服务：须关联已生效销售出库单；审核入库（成本取原明细 cost_price）、作废反向出库。
 * 约定 §6、§7；设计 §5.5、§5.10。
 */
public interface SalReturnService {

    PageResult<SalReturnVO> page(SalReturnQuery q);

    SalReturnDetailVO detail(Long id);

    Long create(SalReturnSaveRequest req);

    void update(Long id, SalReturnSaveRequest req);

    void delete(Long id);

    void audit(Long id);

    void voidOrder(Long id);
}
