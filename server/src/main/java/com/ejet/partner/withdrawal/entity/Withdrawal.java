package com.ejet.partner.withdrawal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("withdrawal")
public class Withdrawal {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String withdrawalNo;
    private Long partnerId;
    private Long payeeId;
    private String settlementType; // PERSONAL_LABOR, INVOICE_COMPANY, INVOICE_SOLE
    private BigDecimal requestedAmount;
    private BigDecimal deductionAmount;
    private BigDecimal paidAmount;
    private String accountSnapshotEncrypted;
    private String accountSnapshotMasked;
    private String state; // REQUESTED, APPROVED, PAYMENT_PENDING, PAID, REJECTED, CANCELLED, PAYMENT_REVIEW
    private String idempotencyKey;
    private String reason;
    private LocalDateTime requestAt;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private LocalDateTime paidAt;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
