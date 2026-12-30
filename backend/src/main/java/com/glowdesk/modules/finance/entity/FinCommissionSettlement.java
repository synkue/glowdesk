package com.glowdesk.modules.finance.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fin_commission_settlement")
public class FinCommissionSettlement extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private Long employeeId;
    private String settleMonth;
    private BigDecimal totalCommission;
    private BigDecimal adjustmentTotal;
    private BigDecimal payableAmount;
    /** PENDING / APPROVED / PAID */
    private String status;
    private Long approvedBy;
    private OffsetDateTime approvedAt;
    private OffsetDateTime paidAt;
    private String remark;
    private Long createdBy;
}
