package com.ejet.partner.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("customer_claim")
public class CustomerClaim {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long applicantPartnerId;
    private String submittedName;
    private String normalizedName;
    private String identityCode;
    private String industry;
    private String region;
    private String contactName;
    private String contactTitle;
    private String contactPhoneEncrypted;
    private String contactPhoneHmac;
    private String projectName;
    private String productCategory;
    private BigDecimal budgetAmount;
    private String expectedSignDate;
    private String demandNote;
    private String matchKeyHash;
    private Long matchedCustomerId;
    private String status;
    private String reason;
    private Long reviewBy;
    private LocalDateTime reviewAt;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
