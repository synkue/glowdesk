package com.glowdesk.modules.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class AppointmentSaveRequest {
    @NotNull(message = "请选择客户")
    private Long customerId;

    @NotNull(message = "请选择服务项目")
    private Long serviceId;

    @NotNull(message = "请选择服务员工")
    private Long employeeId;

    private Long storeId;

    @NotNull(message = "请选择预约日期")
    private LocalDate appointDate;

    @NotNull(message = "请选择预约开始时间")
    private LocalTime startTime;

    @Size(max = 500, message = "备注过长")
    private String remark;

    @Size(max = 20, message = "来源参数不正确")
    private String source;
}
