package com.ejet.partner.integration.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("erp_sync_log")
public class ErpSyncLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String sourceSystem;
    private String entityType;
    private String externalId;
    private Integer sourceVersion;
    private Long localId;
    private String status;
    private String payloadHash;
    private LocalDateTime processedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
