package com.glowdesk.modules.schedule.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class ShiftChangeRequest {
    @NotNull(message = "请选择员工")
    private Long employeeId;
    private Long storeId;
    @NotNull(message = "请选择调班日期")
    private LocalDate targetDate;
    @NotNull(message = "请输入调整后开始时间")
    private LocalTime targetStartTime;
    @NotNull(message = "请输入调整后结束时间")
    private LocalTime targetEndTime;
    private String reason;
}
