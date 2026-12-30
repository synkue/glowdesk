package com.glowdesk.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ai_config")
public class AiConfig extends BaseEntity {
    private Long tenantId;
    private String provider;
    private String baseUrl;
    private String model;
    private String apiKeyEnv;
    private Integer timeoutMs;
    @TableField("input_price_per_1k")
    private BigDecimal inputPricePer1k;
    @TableField("output_price_per_1k")
    private BigDecimal outputPricePer1k;
    private Boolean enabled;
}
