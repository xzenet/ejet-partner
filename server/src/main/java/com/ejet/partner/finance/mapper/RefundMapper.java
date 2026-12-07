package com.ejet.partner.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.finance.entity.Refund;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface RefundMapper extends BaseMapper<Refund> {
    @Select("SELECT * FROM refund WHERE id = #{id} FOR UPDATE")
    Refund selectByIdForUpdate(@Param("id") Long id);
}
