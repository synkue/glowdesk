package com.glowdesk.modules.schedule.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ApproveRequest {
    @NotNull(message = "请选择审批结果")
    private Boolean approved;
    private String remark;
}
