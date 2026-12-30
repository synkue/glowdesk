package com.glowdesk.modules.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("fin_commission_adjust")
public class FinCommissionAdjust implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long employeeId;
    private Long orderId;
    private Long commissionRecordId;
    /** REFUND_REVERSAL / MANUAL_ADJUST */
    private String adjustType;
    private BigDecimal amount;
    private String reason;
    private Long settlementId;
    private Long createdBy;
    private OffsetDateTime createdAt;
}
