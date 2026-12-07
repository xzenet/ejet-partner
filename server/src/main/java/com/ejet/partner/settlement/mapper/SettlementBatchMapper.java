package com.ejet.partner.settlement.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.settlement.entity.SettlementBatch;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface SettlementBatchMapper extends BaseMapper<SettlementBatch> {
    @Select("SELECT * FROM settlement_batch WHERE id = #{id} FOR UPDATE")
    SettlementBatch selectByIdForUpdate(@Param("id") Long id);
}
