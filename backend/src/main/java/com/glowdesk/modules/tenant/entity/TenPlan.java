package com.glowdesk.modules.tenant.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "ten_plan", autoResultMap = true)
public class TenPlan extends BaseEntity {
    private String planCode;
    private String planName;
    private String description;
    private BigDecimal priceMonthly;
    private BigDecimal priceYearly;
    private Integer maxStores;
    private Integer maxEmployees;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> features;
    private Integer trialDays;
    private Integer status;
    private Integer sortOrder;
}
