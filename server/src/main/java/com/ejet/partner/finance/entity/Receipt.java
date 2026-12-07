package com.ejet.partner.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("receipt")
public class Receipt {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String receiptNo;
    private Long orderId;
    private BigDecimal amount;
    private BigDecimal allocatedAmount;
    private BigDecimal unallocatedAmount;
    private String paymentMethod;
    private LocalDateTime receivedAt;
    private String status; // DRAFT, CONFIRMED
    private String externalRef;
    private Long proofFileId;
    private LocalDateTime confirmedAt;
    private Long confirmedBy;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
