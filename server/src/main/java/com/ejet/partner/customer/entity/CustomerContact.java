package com.ejet.partner.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer_contact")
public class CustomerContact {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private String name;
    private String encryptedPhone;
    private String phoneMasked;
    private String phoneHmac;
    private String role;
    private String contactScope;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
