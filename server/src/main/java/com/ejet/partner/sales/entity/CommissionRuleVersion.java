package com.ejet.partner.sales.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("commission_rule_version")
public class CommissionRuleVersion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ruleId;
    private Integer version;
    private String scope; // PARTNER_PRODUCT, PARTNER_CATEGORY, PARTNER_DEFAULT, RANK_PRODUCT, RANK_CATEGORY, RANK_DEFAULT, CATEGORY_DEFAULT, PLATFORM_DEFAULT
    private Long partnerId;
    private String rankCode; // NORMAL, BRONZE, SILVER, GOLD or custom rankCode
    private Long categoryId;
    private Long productId;
    private String categoryType; // PC_HARDWARE, CONSUMABLE, SOFTWARE, INTEGRATION
    private String basisType; // TAX_INCLUDED, TAX_EXCLUDED
    private String calcMode; // FIXED_RATE, GROSS_PROFIT_RATE
    private BigDecimal rate;
    private BigDecimal minMarginRate;
    private BigDecimal belowLineFactor;
    private LocalDateTime validFrom;
    private LocalDateTime validTo;
    private String status; // DRAFT, PUBLISHED, RETIRED
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
