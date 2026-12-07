package com.ejet.partner.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("receipt_allocation")
public class ReceiptAllocation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long receiptId;
    private Long orderItemId;
    private BigDecimal amount;
    private BigDecimal refundedAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
