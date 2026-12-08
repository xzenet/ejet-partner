package com.ejet.partner.sales.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sales_order_item")
public class SalesOrderItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long productId;
    private String productSnapshot;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
    private BigDecimal discount;
    private BigDecimal tax;
    private BigDecimal grossAmount;
    private BigDecimal commissionBase;
    private BigDecimal internalCostSnapshot;
    private BigDecimal specialRate;
    private Boolean specialRateApproved;
    private BigDecimal rateSnapshot;
    private String basisTypeSnapshot;
    private Long ruleVersionId;
    private BigDecimal expectedCommission;
    private String calcFormulaDesc;
    private BigDecimal netReceivedAmount;
    private BigDecimal cumulativeAccruedCommission;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
