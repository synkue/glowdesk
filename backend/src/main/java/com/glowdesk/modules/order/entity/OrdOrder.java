package com.glowdesk.modules.order.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ord_order")
public class OrdOrder extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private String orderNo;
    private Long customerId;
    private String customerName;
    private Long cashierId;
    private Long appointmentId;
    private Long couponUserId;
    private BigDecimal totalAmount;
    private BigDecimal discountAmount;
    private BigDecimal memberDiscountAmount;
    private BigDecimal couponAmount;
    private Integer pointsUsed;
    private BigDecimal pointsDeductAmount;
    private BigDecimal receivableAmount;
    private BigDecimal paidAmount;
    private BigDecimal refundedAmount;
    /** HOLD / UNPAID / PAID / PARTIAL_REFUNDED / REFUNDED / CANCELLED */
    private String status;
    private String remark;
    private String priceAdjustReason;
    private Long priceAdjustedBy;
    private OffsetDateTime paidAt;
}
