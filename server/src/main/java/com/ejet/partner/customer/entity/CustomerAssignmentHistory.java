package com.ejet.partner.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer_assignment_history")
public class CustomerAssignmentHistory {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private Long partnerId;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Long sourceClaimId;
    private Long approvedBy;
    private String reason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
