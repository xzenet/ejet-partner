package com.ejet.partner.partner.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("partner_payee")
public class PartnerPayee {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long partnerId;
    private String holder;
    private String encryptedAccount;
    private String accountMasked;
    private String bank;
    private String status;
    private LocalDateTime verifiedAt;
    private Long verifiedBy;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
