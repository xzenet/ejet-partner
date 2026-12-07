package com.ejet.partner.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("product_asset")
public class ProductAsset {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private Long fileId;
    private String title;
    private String assetUrl;
    private String visibility;
    private String assetType;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
}
