package com.lighterp.module.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.purchase.entity.PurOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurOrderMapper extends BaseMapper<PurOrder> {

    @Select("SELECT * FROM pur_order WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    PurOrder selectForUpdate(@Param("id") Long id);

    @Select("SELECT MAX(order_no) FROM pur_order WHERE order_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxOrderNo(@Param("dayPrefix") String dayPrefix);
}
