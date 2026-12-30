package com.glowdesk.modules.schedule.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sch_shift_change")
public class SchShiftChange extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private Long employeeId;
    private LocalDate originalDate;
    private LocalDate targetDate;
    private LocalTime originalStartTime;
    private LocalTime originalEndTime;
    private LocalTime targetStartTime;
    private LocalTime targetEndTime;
    private String reason;
    private String status;
    private Long approverId;
}
