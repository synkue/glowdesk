package com.glowdesk.modules.finance.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;

@Data
@TableName(value = "fin_settlement", autoResultMap = true)
public class FinSettlement implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long storeId;
    /** DAY / MONTH */
    private String settleType;
    private String period;
    private BigDecimal revenue;
    private Integer orderCount;
    private BigDecimal refundAmount;
    private BigDecimal rechargeAmount;
    private BigDecimal balanceConsume;
    private BigDecimal commissionAmount;
    private BigDecimal goodsCost;
    private BigDecimal grossProfit;
    private BigDecimal cashInflow;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> snapshot;
    private Long createdBy;
    private OffsetDateTime createdAt;
}
