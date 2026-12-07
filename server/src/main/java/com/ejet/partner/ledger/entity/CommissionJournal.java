package com.ejet.partner.ledger.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("commission_journal")
public class CommissionJournal {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String journalNo;
    private Long partnerId;
    private String eventType;
    private String sourceType;
    private Long sourceId;
    private String idempotencyKey;
    private LocalDateTime occurredAt;
    private String reason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
