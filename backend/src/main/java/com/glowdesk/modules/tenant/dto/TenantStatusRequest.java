package com.glowdesk.modules.tenant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TenantStatusRequest {
    @NotBlank(message = "请选择状态")
    private String status;

    @Size(max = 255, message = "原因过长")
    private String reason;
}
