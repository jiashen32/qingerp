package com.lighterp.module.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.sales.entity.SalReturn;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SalReturnMapper extends BaseMapper<SalReturn> {

    @Select("SELECT * FROM sal_return WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    SalReturn selectForUpdate(@Param("id") Long id);

    @Select("SELECT MAX(return_no) FROM sal_return WHERE return_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxReturnNo(@Param("dayPrefix") String dayPrefix);
}
