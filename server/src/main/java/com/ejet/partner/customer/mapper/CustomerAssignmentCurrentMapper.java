package com.ejet.partner.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.customer.entity.CustomerAssignmentCurrent;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CustomerAssignmentCurrentMapper extends BaseMapper<CustomerAssignmentCurrent> {
    @Select("SELECT * FROM customer_assignment_current WHERE customer_id = #{customerId} FOR UPDATE")
    CustomerAssignmentCurrent selectByCustomerIdForUpdate(@Param("customerId") Long customerId);
}
