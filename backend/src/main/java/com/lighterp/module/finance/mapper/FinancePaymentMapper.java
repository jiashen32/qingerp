package com.lighterp.module.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lighterp.module.finance.entity.FinPayment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FinancePaymentMapper extends BaseMapper<FinPayment> {

    @Select("SELECT MAX(payment_no) FROM fin_payment WHERE payment_no LIKE CONCAT(#{dayPrefix}, '%')")
    String maxPaymentNo(@Param("dayPrefix") String dayPrefix);
}
