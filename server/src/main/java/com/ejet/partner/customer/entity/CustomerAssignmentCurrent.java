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
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
