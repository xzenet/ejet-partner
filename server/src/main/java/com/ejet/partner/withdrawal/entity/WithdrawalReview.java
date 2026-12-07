package com.ejet.partner.withdrawal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("withdrawal_review")
public class WithdrawalReview {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long withdrawalId;
    private String action;
    private Long reviewerId;
    private String note;
    private LocalDateTime happenedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
