package com.glowdesk.modules.schedule.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class LeaveSaveRequest {
    @NotNull(message = "请选择员工")
    private Long employeeId;
    private Long storeId;
    private String leaveType;
    @NotNull(message = "请选择开始日期")
    private LocalDate startDate;
    @NotNull(message = "请选择结束日期")
    private LocalDate endDate;
    private String reason;
}
