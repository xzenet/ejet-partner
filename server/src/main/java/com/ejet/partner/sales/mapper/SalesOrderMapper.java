package com.ejet.partner.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ejet.partner.sales.entity.SalesOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface SalesOrderMapper extends BaseMapper<SalesOrder> {
    @Select("SELECT * FROM sales_order WHERE id = #{id} FOR UPDATE")
    SalesOrder selectByIdForUpdate(@Param("id") Long id);
}
