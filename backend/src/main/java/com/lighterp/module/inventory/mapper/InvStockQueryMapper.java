package com.lighterp.module.inventory.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.module.inventory.vo.StockItemVO;
import com.lighterp.module.inventory.vo.WarningVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 库存查询（手写 SQL，join 商品与仓库）。
 */
@Mapper
public interface InvStockQueryMapper {

    IPage<StockItemVO> selectStockPage(Page<StockItemVO> page, @Param("warehouseId") Long warehouseId,
                                       @Param("keyword") String keyword, @Param("warnType") String warnType);

    List<StockItemVO> selectByProduct(Long productId);

    /** 缺货预警（含无库存记录但 min_stock>0 的商品） */
    IPage<WarningVO> selectWarningPage(Page<WarningVO> page, @Param("type") String type,
                                       @Param("warehouseId") Long warehouseId, @Param("keyword") String keyword);

    long countLowWarnings();
}
