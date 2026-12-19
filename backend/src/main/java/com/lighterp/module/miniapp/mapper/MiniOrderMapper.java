package com.lighterp.module.miniapp.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.module.miniapp.vo.MiniOrderVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 小程序单据聚合查询（采购/销售/库存各单据表 UNION ALL 分页）。
 */
@Mapper
public interface MiniOrderMapper {

    /**
     * 按分组分页查询单据。
     *
     * @param page     分页参数
     * @param bizGroup 分组：purchase / sales / stock
     * @param status   状态筛选（可空）
     * @return 分页结果（按创建时间倒序）
     */
    IPage<MiniOrderVO> selectOrderPage(Page<MiniOrderVO> page,
                                       @Param("bizGroup") String bizGroup,
                                       @Param("status") Integer status);
}
