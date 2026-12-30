package com.glowdesk.modules.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("ord_order_item")
public class OrdOrderItem implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long orderId;
    /** SERVICE / GOODS */
    private String itemType;
    private Long itemId;
    private String itemName;
    private BigDecimal price;
    private Integer quantity;
    private BigDecimal amount;
    private BigDecimal discountAmount;
    private BigDecimal actualAmount;
    private BigDecimal refundedAmount;
    private Integer refundedQuantity;
    private OffsetDateTime createdAt;
}
