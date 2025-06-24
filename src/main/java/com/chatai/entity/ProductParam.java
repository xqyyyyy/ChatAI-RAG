package com.chatai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("product_params")
public class ProductParam {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fileId;
    private String paramName;
    private String paramValue;
    private LocalDateTime createdTime;
    private String productId;
    private String productName;

    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
} 