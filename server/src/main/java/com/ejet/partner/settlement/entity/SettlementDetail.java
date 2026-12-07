package com.ejet.partner.settlement.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("settlement_detail")
public class SettlementDetail {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long batchId;
    private Long accrualId;
    private Long partnerId;
    private BigDecimal settledAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
