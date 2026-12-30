package com.glowdesk.modules.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@TableName("fin_commission_settlement_item")
public class FinCommissionSettlementItem implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long settlementId;
    /** RECORD / ADJUST */
    private String itemType;
    private Long refId;
    private BigDecimal amount;
}
