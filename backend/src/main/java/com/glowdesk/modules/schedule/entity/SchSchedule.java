package com.glowdesk.modules.schedule.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sch_schedule")
public class SchSchedule extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private Long employeeId;
    private LocalDate workDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String shiftType;
    private String remark;
}
