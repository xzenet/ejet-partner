package com.ejet.partner.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.finance.entity.Receipt;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface ReceiptMapper extends BaseMapper<Receipt> {
    @Select("SELECT * FROM receipt WHERE id = #{id} FOR UPDATE")
    Receipt selectByIdForUpdate(@Param("id") Long id);
}
