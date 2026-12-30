package com.glowdesk.modules.payment.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("pay_refund")
public class PayRefund extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private Long orderId;
    private String refundNo;
    private BigDecimal amount;
    private String refundType;
    private String reason;
    /** PENDING / APPROVED / REJECTED / SUCCESS */
    private String status;
    private Long appliedBy;
    private Long auditedBy;
    private String auditRemark;
    private OffsetDateTime auditedAt;
    private OffsetDateTime processedAt;
    private String idempotentKey;
}
