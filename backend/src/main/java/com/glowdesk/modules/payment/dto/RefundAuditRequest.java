package com.glowdesk.modules.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RefundAuditRequest {
    @NotNull(message = "请选择审核结果")
    private Boolean approve;

    @Size(max = 255, message = "审核备注过长")
    private String auditRemark;
}
