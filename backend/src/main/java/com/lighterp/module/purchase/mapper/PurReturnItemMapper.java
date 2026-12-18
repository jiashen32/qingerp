package com.lighterp.module.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.purchase.entity.PurReturnItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurReturnItemMapper extends BaseMapper<PurReturnItem> {

    /**
     * 某原采购单项下已生效退货单的同商品退货数量合计（草稿/已作废不计）。
     */
    @Select("SELECT COALESCE(SUM(ri.qty), 0) FROM pur_return_item ri "
            + "JOIN pur_return r ON r.id = ri.return_id AND r.deleted = 0 AND r.status = 1 "
            + "WHERE r.source_order_id = #{sourceOrderId} AND ri.product_id = #{productId}")
    java.math.BigDecimal sumEffectiveReturned(@Param("sourceOrderId") Long sourceOrderId,
                                              @Param("productId") Long productId);
}
