package com.glowdesk.modules.tenant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("ten_subscription")
public class TenSubscription {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long planId;
    private String action;
    private Integer months;
    private BigDecimal amount;
    private OffsetDateTime startAt;
    private OffsetDateTime endAt;
    private Long operatorId;
    private String remark;
    private OffsetDateTime createdAt;
}
