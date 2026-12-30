package com.glowdesk.modules.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("pay_refund_leg")
public class PayRefundLeg implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long refundId;
    private Long originalTransactionId;
    private Long refundTransactionId;
    private String channel;
    private BigDecimal amount;
    private Long cardId;
    private Integer restoredPoints;
    private String remark;
    private OffsetDateTime createdAt;
}
