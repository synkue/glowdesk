package com.glowdesk.modules.finance.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fin_commission_record")
public class FinCommissionRecord extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private Long employeeId;
    private Long orderId;
    private Long orderItemId;
    private Long ruleId;
    private String ruleName;
    private BigDecimal baseAmount;
    private BigDecimal rate;
    private BigDecimal fixedAmount;
    private BigDecimal commissionAmount;
    /** PENDING / CONFIRMED / SETTLED / REVERSED */
    private String status;
    private Long settlementId;
}
