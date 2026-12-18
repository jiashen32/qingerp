package com.lighterp.module.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.sales.entity.SalOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SalOrderMapper extends BaseMapper<SalOrder> {

    @Select("SELECT * FROM sal_order WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    SalOrder selectForUpdate(@Param("id") Long id);

    @Select("SELECT MAX(order_no) FROM sal_order WHERE order_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxOrderNo(@Param("dayPrefix") String dayPrefix);
}
