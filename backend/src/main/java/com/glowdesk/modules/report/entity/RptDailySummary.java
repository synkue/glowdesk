package com.glowdesk.modules.report.entity;

import com.glowdesk.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("rpt_daily_summary")
public class RptDailySummary extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private LocalDate statDate;
    private BigDecimal revenue;
    private Integer orderCount;
    private Integer customerCount;
    private Integer newCustomers;
    private BigDecimal rechargeAmount;
    private BigDecimal refundAmount;
    private BigDecimal memberBalanceConsume;
    private BigDecimal avgOrderAmount;
    private BigDecimal goodsCost;
    private BigDecimal commissionAmount;
    private BigDecimal grossProfit;
}
