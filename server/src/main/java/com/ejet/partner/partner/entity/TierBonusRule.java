package com.ejet.partner.partner.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("tier_bonus_rule")
public class TierBonusRule {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private BigDecimal minMonthlySales;
    private BigDecimal maxMonthlySales;
    private BigDecimal bonusRate;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
