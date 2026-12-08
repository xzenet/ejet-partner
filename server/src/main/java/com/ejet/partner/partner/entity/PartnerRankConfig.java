package com.ejet.partner.partner.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("partner_rank_config")
public class PartnerRankConfig {
    @TableId
    private String rankCode;
    private String rankName;
    private BigDecimal minReceivedSales;
    private Integer maxActiveClaims;
    private Integer leadProtectDays;
    private Integer oppProtectDays;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
