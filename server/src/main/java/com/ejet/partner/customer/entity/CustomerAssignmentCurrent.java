package com.ejet.partner.customer.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer_assignment_current")
public class CustomerAssignmentCurrent {
    @TableId
    private Long customerId;
    private Long partnerId;
    private Long assignmentId;
    private LocalDateTime protectionUntil;
    private String protectionStage; // LEAD_PROTECTED, OPP_PROTECTED, DEAL_BOUND, RELEASED
    private Integer renewCount;
    private LocalDateTime firstDealAt;
    private LocalDateTime releasedAt;
    private String releasedReason;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
