package com.glowdesk.modules.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("inv_purchase")
public class InvPurchase extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private String purchaseNo;
    private Long supplierId;
    private BigDecimal totalAmount;
    /** DRAFT / CONFIRMED / CANCELLED */
    private String status;
    private Long operatorId;
    private String remark;
    private OffsetDateTime confirmedAt;
}
