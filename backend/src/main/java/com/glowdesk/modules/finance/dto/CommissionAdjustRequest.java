package com.glowdesk.modules.finance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CommissionAdjustRequest {
    @NotNull(message = "请选择员工")
    private Long employeeId;

    @NotNull(message = "请输入调整金额")
    private BigDecimal amount;

    @NotBlank(message = "请输入调整原因")
    @Size(max = 255, message = "原因过长")
    private String reason;

    private Long orderId;
}
