package com.glowdesk.modules.schedule.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class AttendanceSaveRequest {
    @NotNull(message = "请选择员工")
    private Long employeeId;
    private Long storeId;
    @NotNull(message = "请选择日期")
    private LocalDate workDate;
    private java.time.OffsetDateTime checkIn;
    private java.time.OffsetDateTime checkOut;
    private String status;
    private String remark;
}
