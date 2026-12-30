package com.glowdesk.modules.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("pay_transaction")
public class PayTransaction implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long orderId;
    private String payNo;
    private String transactionNo;
    /** PAY / REFUND */
    private String direction;
    /** CASH / WECHAT / ALIPAY / BANK_CARD / MEMBER_BALANCE / TIMES_CARD */
    private String channel;
    private BigDecimal amount;
    private String status;
    private Long cardId;
    private Long relatedTxId;
    private Long refundId;
    private String idempotentKey;
    private String channelTradeNo;
    private String remark;
    private OffsetDateTime paidAt;
    private OffsetDateTime createdAt;
}
