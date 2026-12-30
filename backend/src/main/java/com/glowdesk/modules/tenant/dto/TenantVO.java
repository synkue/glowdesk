package com.glowdesk.modules.tenant.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Data
public class TenantVO {
    private Long id;
    private String tenantCode;
    private String name;
    private String industry;
    private String contactName;
    private String contactPhone;
    private Long planId;
    private String planName;
    private OffsetDateTime planExpireAt;
    private String status;
    private Integer maxStores;
    private Integer maxEmployees;
    private List<String> features;
    private String rejectReason;
    private OffsetDateTime createdAt;
    private long storeCount;
    private long employeeCount;
    private long userCount;
    private long customerCount;
    private long orderCount;
    private BigDecimal revenue;
    private BigDecimal rechargeAmount;
    private BigDecimal balanceAmount;
}
