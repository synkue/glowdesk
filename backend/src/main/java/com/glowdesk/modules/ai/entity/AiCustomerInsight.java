package com.glowdesk.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.OffsetDateTime;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "ai_customer_insight", autoResultMap = true)
public class AiCustomerInsight extends BaseEntity {
    private Long tenantId;
    private Long customerId;
    private Integer churnRiskScore;
    private String churnRiskLevel;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> portraitJson;
    private String insightSummary;
    private String followUpAdvice;
    private String model;
    private OffsetDateTime generatedAt;
}
