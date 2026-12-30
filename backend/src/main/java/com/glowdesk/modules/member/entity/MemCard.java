package com.glowdesk.modules.member.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mem_card")
public class MemCard extends BaseEntity {
    private Long tenantId;
    private Long customerId;
    private Long storeId;
    private String cardNo;
    /** STORED_VALUE / TIMES / PACKAGE */
    private String cardType;
    private String cardName;
    private BigDecimal balance;
    private BigDecimal giftBalance;
    private BigDecimal principalBalance;
    private BigDecimal totalRecharge;
    private BigDecimal totalGift;
    private Integer remainingTimes;
    private Integer totalTimes;
    private String status;
    private OffsetDateTime expireAt;
    private OffsetDateTime openedAt;
    private String remark;
}
