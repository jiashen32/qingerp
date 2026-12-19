package com.lighterp.module.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.inventory.entity.InvTransfer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InvTransferMapper extends BaseMapper<InvTransfer> {

    @Select("SELECT id, transfer_no, from_warehouse_id, to_warehouse_id, transfer_date, status, remark, audit_by, audit_time, create_by, create_time, update_by, update_time, deleted FROM inv_transfer WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    InvTransfer selectForUpdate(@Param("id") Long id);
}
