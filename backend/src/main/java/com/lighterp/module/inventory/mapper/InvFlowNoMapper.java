package com.lighterp.module.inventory.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 库存类单据当日最大单号查询（供 SeqService.nextNo 的 maxNoSupplier 回填序号）。
 */
@Mapper
public interface InvFlowNoMapper {

    @Select("SELECT MAX(adjust_no) FROM inv_adjust WHERE adjust_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxAdjustNo(@Param("dayPrefix") String dayPrefix);

    @Select("SELECT MAX(check_no) FROM inv_check WHERE check_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxCheckNo(@Param("dayPrefix") String dayPrefix);

    @Select("SELECT MAX(transfer_no) FROM inv_transfer WHERE transfer_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxTransferNo(@Param("dayPrefix") String dayPrefix);
}
