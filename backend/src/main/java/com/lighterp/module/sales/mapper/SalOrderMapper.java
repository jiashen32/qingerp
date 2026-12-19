package com.lighterp.module.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.sales.entity.SalOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SalOrderMapper extends BaseMapper<SalOrder> {

    @Select("SELECT id, order_no, customer_id, warehouse_id, order_date, salesperson_id, total_qty, total_amount, received_amount, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time, deleted FROM sal_order WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    SalOrder selectForUpdate(@Param("id") Long id);

    @Select("SELECT MAX(order_no) FROM sal_order WHERE order_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxOrderNo(@Param("dayPrefix") String dayPrefix);
}
