package com.lighterp.module.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.purchase.entity.PurOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurOrderMapper extends BaseMapper<PurOrder> {

    @Select("SELECT id, order_no, supplier_id, warehouse_id, order_date, handler_id, total_qty, total_amount, paid_amount, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time, deleted FROM pur_order WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    PurOrder selectForUpdate(@Param("id") Long id);

    @Select("SELECT MAX(order_no) FROM pur_order WHERE order_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxOrderNo(@Param("dayPrefix") String dayPrefix);
}
