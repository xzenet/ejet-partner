package com.ejet.partner.withdrawal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.withdrawal.entity.Withdrawal;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface WithdrawalMapper extends BaseMapper<Withdrawal> {
    @Select("SELECT * FROM withdrawal WHERE id = #{id} FOR UPDATE")
    Withdrawal selectByIdForUpdate(@Param("id") Long id);
}
