package com.ejet.partner.settlement.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("settlement_batch")
public class SettlementBatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String batchNo;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String policySnapshot;
    private BigDecimal totalAmount;
    private String status; // PREVIEW, APPROVED
    private Long approvedBy;
    private LocalDateTime approvedAt;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
