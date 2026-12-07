package com.ejet.partner.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.customer.entity.Customer;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CustomerMapper extends BaseMapper<Customer> {
    @Select("SELECT * FROM customer WHERE id = #{id} FOR UPDATE")
    Customer selectByIdForUpdate(@Param("id") Long id);
}
