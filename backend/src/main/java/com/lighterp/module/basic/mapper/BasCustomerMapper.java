package com.lighterp.module.basic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.basic.entity.BasCustomer;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BasCustomerMapper extends BaseMapper<BasCustomer> {
}
