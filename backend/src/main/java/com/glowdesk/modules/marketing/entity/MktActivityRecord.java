package com.glowdesk.modules.marketing.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("mkt_activity_record")
public class MktActivityRecord implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long activityId;
    private Long customerId;
    private Long orderId;
    private Long cardId;
    private BigDecimal discountAmount;
    private String description;
    private OffsetDateTime createdAt;
}
