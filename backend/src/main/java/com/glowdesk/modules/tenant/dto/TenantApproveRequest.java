package com.glowdesk.modules.tenant.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TenantApproveRequest {
    @NotNull(message = "请选择审核结果")
    private Boolean approved;

    @Size(max = 255, message = "原因过长")
    private String reason;
}
