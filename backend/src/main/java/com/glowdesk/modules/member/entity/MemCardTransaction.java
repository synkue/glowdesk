package com.glowdesk.modules.member.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("mem_card_transaction")
public class MemCardTransaction implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long cardId;
    private Long customerId;
    private Long storeId;
    private String txNo;
    /** RECHARGE / GIFT / CONSUME / REFUND / RECHARGE_REFUND / ADJUST / EXPIRE / TRANSFER / TIMES_DEDUCT / TIMES_REFUND */
    private String txType;
    private BigDecimal amount;
    private BigDecimal giftAmount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private BigDecimal giftBefore;
    private BigDecimal giftAfter;
    private Integer timesChange;
    private Integer timesBefore;
    private Integer timesAfter;
    private Long orderId;
    private Long relatedTxId;
    private Long operatorId;
    private String idempotentKey;
    private String remark;
    private OffsetDateTime createdAt;
}
