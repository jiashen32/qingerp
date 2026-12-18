package com.lighterp.module.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.inventory.entity.InvCheck;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InvCheckMapper extends BaseMapper<InvCheck> {

    @Select("SELECT * FROM inv_check WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    InvCheck selectForUpdate(@Param("id") Long id);
}
