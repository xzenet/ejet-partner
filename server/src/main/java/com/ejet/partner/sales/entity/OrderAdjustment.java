package com.ejet.partner.sales.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("order_adjustment")
public class OrderAdjustment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long originalOrderId;
    private Long orderItemId;
    private String type;
    private String reason;
    private BigDecimal delta;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
