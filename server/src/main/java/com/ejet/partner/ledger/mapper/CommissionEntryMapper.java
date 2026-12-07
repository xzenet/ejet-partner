package com.ejet.partner.ledger.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.ledger.entity.CommissionEntry;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface CommissionEntryMapper extends BaseMapper<CommissionEntry> {
    @Select("SELECT journal_id, SUM(signed_amount) AS net_sum FROM commission_entry GROUP BY journal_id HAVING SUM(signed_amount) <> 0")
    List<Map<String, Object>> findUnbalancedJournals();

    @Select("SELECT account_bucket, SUM(signed_amount) AS total FROM commission_entry WHERE partner_id = #{partnerId} GROUP BY account_bucket")
    List<Map<String, Object>> sumByBucketForPartner(@Param("partnerId") Long partnerId);
}
