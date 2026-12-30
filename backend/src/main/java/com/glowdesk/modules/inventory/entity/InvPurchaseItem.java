package com.glowdesk.modules.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@TableName("inv_purchase_item")
public class InvPurchaseItem implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long purchaseId;
    private Long productId;
    private String productName;
    private Integer quantity;
    private BigDecimal costPrice;
    private BigDecimal amount;
}
