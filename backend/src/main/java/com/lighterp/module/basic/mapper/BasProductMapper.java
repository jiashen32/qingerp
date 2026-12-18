package com.lighterp.module.basic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.basic.entity.BasProduct;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BasProductMapper extends BaseMapper<BasProduct> {
}
