package com.ejet.partner.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("business_audit")
public class BusinessAudit {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long actorId;
    private String actorRole;
    private String action;
    private String targetType;
    private String targetId;
    private String beforeRedacted;
    private String afterRedacted;
    private String reason;
    private String requestId;
    private LocalDateTime occurredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
