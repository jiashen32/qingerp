package com.lighterp.module.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.inventory.entity.InvAdjust;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InvAdjustMapper extends BaseMapper<InvAdjust> {

    @Select("SELECT id, adjust_no, warehouse_id, adjust_type, reason, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time, deleted FROM inv_adjust WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    InvAdjust selectForUpdate(@Param("id") Long id);
}
