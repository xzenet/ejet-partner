package com.ejet.partner.ledger.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("commission_accrual")
public class CommissionAccrual {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderItemId;
    private String sourceType; // RECEIPT, REFUND
    private Long sourceId;
    private Long partnerId;
    private BigDecimal signedAmount;
    private LocalDateTime eligibleAt;
    private Boolean settled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
