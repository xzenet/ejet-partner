package com.ejet.partner.withdrawal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("payment_voucher")
public class PaymentVoucher {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long withdrawalId;
    private String transactionNo;
    private BigDecimal actualAmount;
    private BigDecimal deductionAmount;
    private Long proofFileId;
    private Long verifiedBy;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
