package com.glowdesk.modules.schedule.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
public class ScheduleBatchRequest {
    @NotEmpty(message = "请选择员工")
    private List<Long> employeeIds;
    @NotNull(message = "请选择开始日期")
    private LocalDate startDate;
    @NotNull(message = "请选择结束日期")
    private LocalDate endDate;
    @NotNull(message = "请输入上班时间")
    private LocalTime startTime;
    @NotNull(message = "请输入下班时间")
    private LocalTime endTime;
    private String shiftType = "FULL";
    private String remark;
}
