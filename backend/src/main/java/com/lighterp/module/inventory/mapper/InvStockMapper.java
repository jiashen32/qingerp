package com.lighterp.module.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.inventory.entity.InvStock;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InvStockMapper extends BaseMapper<InvStock> {

    /**
     * 确保 (warehouse_id, product_id) 行存在（不存在则以 0 库存初始化）。
     * 依赖唯一键 uk_wh_product，并发下安全。
     */
    @Insert("INSERT INTO inv_stock (warehouse_id, product_id, quantity, avg_cost, update_time) "
            + "VALUES (#{warehouseId}, #{productId}, 0, 0, NOW()) "
            + "ON DUPLICATE KEY UPDATE quantity = quantity")
    int lockOrInit(@Param("warehouseId") Long warehouseId, @Param("productId") Long productId);

    /**
     * 行锁读取库存（必须在事务内调用）。
     */
    @Select("SELECT id, warehouse_id, product_id, quantity, avg_cost, update_time FROM inv_stock "
            + "WHERE warehouse_id = #{warehouseId} AND product_id = #{productId} FOR UPDATE")
    InvStock selectForUpdate(@Param("warehouseId") Long warehouseId, @Param("productId") Long productId);
}
