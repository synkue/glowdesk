package com.glowdesk.modules.employee.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "emp_commission_rule", autoResultMap = true)
public class EmpCommissionRule extends BaseEntity {
    private Long tenantId;
    private String ruleName;
    /** ORDER_PERCENT / SERVICE_PERCENT / GOODS_PERCENT / SERVICE_FIXED / ORDER_FIXED */
    private String ruleType;
    /** ALL / SERVICE / CATEGORY / GOODS */
    private String targetType;
    private Long targetId;
    private Long employeeId;
    private BigDecimal rate;
    private BigDecimal fixedAmount;
    /** 阶梯提成：[{ "threshold": 0, "rate": 5 }, ...] 按 base_amount 落入区间取 rate */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Map<String, Object>> tiers;
    private Integer priority;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
