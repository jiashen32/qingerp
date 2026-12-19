package com.lighterp.module.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.inventory.entity.InvCheck;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InvCheckMapper extends BaseMapper<InvCheck> {

    @Select("SELECT id, check_no, warehouse_id, check_date, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time, deleted FROM inv_check WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    InvCheck selectForUpdate(@Param("id") Long id);
}
