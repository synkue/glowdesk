package com.glowdesk.modules.tenant.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class TenantRenewRequest {
    @NotNull(message = "请选择套餐")
    private Long planId;

    @NotNull(message = "请填写续费月数")
    @Min(value = 1, message = "续费月数至少为 1")
    @Max(value = 120, message = "续费月数过大")
    private Integer months;

    private BigDecimal amount;

    @Size(max = 255, message = "备注过长")
    private String remark;
}
