package com.glowdesk.modules.schedule.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
public class ScheduleSaveRequest {
    @NotNull(message = "请选择员工")
    private Long employeeId;
    private Long storeId;
    @NotNull(message = "请选择排班日期")
    private LocalDate workDate;
    @NotNull(message = "请输入上班时间")
    private LocalTime startTime;
    @NotNull(message = "请输入下班时间")
    private LocalTime endTime;
    private String shiftType;
    private String remark;
}
