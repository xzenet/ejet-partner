package com.ejet.partner.ledger.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.ledger.entity.PartnerBalance;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface PartnerBalanceMapper extends BaseMapper<PartnerBalance> {
    @Select("SELECT * FROM partner_balance WHERE partner_id = #{partnerId} FOR UPDATE")
    PartnerBalance selectByPartnerIdForUpdate(@Param("partnerId") Long partnerId);
}
