package com.ejet.partner.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.customer.entity.CustomerClaim;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CustomerClaimMapper extends BaseMapper<CustomerClaim> {
    @Select("SELECT * FROM customer_claim WHERE id = #{id} FOR UPDATE")
    CustomerClaim selectByIdForUpdate(@Param("id") Long id);
}
