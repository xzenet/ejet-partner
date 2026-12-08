package com.ejet.partner.ledger.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("journal_reconcile_mark")
public class JournalReconcileMark {
    @TableId
    private Long journalId;
    private Integer reconciledFlag; // 0:未核对 1:已核对 2:异常
    private String reconcileRemark;
    private Long checkedBy;
    private LocalDateTime checkedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
