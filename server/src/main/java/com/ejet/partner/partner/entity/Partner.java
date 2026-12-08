package com.ejet.partner.partner.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("partner")
public class Partner {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String code;
    private String displayName;
    private String type;
    private String status;
    private Boolean riskFrozen;
    private Long agreementId;
    private Long referrerPartnerId;
    private LocalDateTime mentorValidUntil;
    private String rankCode;
    private LocalDateTime approvedAt;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
