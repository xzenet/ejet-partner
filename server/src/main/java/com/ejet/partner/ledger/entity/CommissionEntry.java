package com.ejet.partner.ledger.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("commission_entry")
public class CommissionEntry {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long journalId;
    private Long partnerId;
    private String accountBucket; // SOURCE, PENDING, AVAILABLE, FROZEN, PAID, RECOVERY, DEDUCTION
    private BigDecimal signedAmount;
    private String currency;
    private Long sourceAccrualId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
