package com.lighterp.module.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.purchase.entity.PurReturn;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurReturnMapper extends BaseMapper<PurReturn> {

    @Select("SELECT * FROM pur_return WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    PurReturn selectForUpdate(@Param("id") Long id);

    @Select("SELECT MAX(return_no) FROM pur_return WHERE return_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxReturnNo(@Param("dayPrefix") String dayPrefix);
}
