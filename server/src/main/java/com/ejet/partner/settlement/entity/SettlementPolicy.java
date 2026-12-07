package com.ejet.partner.settlement.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("settlement_policy")
public class SettlementPolicy {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String timezone;
    private String cycle;
    private Integer cutoffDay;
    private Integer unlockDelayDays;
    private Integer windowStartDay;
    private Integer windowEndDay;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private BigDecimal dualReviewThreshold;
    private Boolean requireDualReview;
    private String status;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
