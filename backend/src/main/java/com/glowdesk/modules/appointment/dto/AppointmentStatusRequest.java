package com.glowdesk.modules.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AppointmentStatusRequest {
    @NotBlank(message = "请选择目标状态")
    private String status;

    @Size(max = 255, message = "原因过长")
    private String reason;
}
