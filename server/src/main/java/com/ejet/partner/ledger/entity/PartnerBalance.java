package com.ejet.partner.ledger.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("partner_balance")
public class PartnerBalance {
    @TableId
    private Long partnerId;
    private BigDecimal pending;
    private BigDecimal available;
    private BigDecimal frozen;
    private BigDecimal paid;
    private BigDecimal recovery;
    private BigDecimal deduction;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
