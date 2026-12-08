package com.ejet.partner.sales.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sales_order")
public class SalesOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long customerId;
    private Long assignmentId;
    private Long partnerIdSnapshot;
    private String projectName;
    private String categoryType;
    private String status; // DRAFT, CONFIRMED, FULFILLED, CLOSED
    private String deliveryStatus; // PENDING, IN_PROGRESS, DELIVERED
    private String receiptStatus; // UNPAID, PARTIAL, PAID
    private Boolean zeroCommissionApproved;
    private LocalDateTime confirmedAt;
    private BigDecimal grossAmount;
    private BigDecimal netAmount;
    private BigDecimal receivedAmount;
    private BigDecimal expectedCommission;
    private BigDecimal internalCostAmount;
    private Boolean isFinalSettled;
    private String internalRemark;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
