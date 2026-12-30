package com.glowdesk.modules.finance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class CommissionRuleSaveRequest {
    @NotBlank(message = "请输入规则名称")
    @Size(max = 100, message = "规则名称过长")
    private String ruleName;

    /** PERCENT / FIXED / TIERED */
    private String ruleType = "PERCENT";

    /** ALL / SERVICE / GOODS / CATEGORY */
    private String targetType = "ALL";

    private Long targetId;

    private Long employeeId;

    @DecimalMin(value = "0", message = "提成比例不能为负")
    private BigDecimal rate = BigDecimal.ZERO;

    @DecimalMin(value = "0", message = "固定提成不能为负")
    private BigDecimal fixedAmount = BigDecimal.ZERO;

    private List<Map<String, Object>> tiers;

    private Integer priority = 10;

    private Integer status = 1;
}
