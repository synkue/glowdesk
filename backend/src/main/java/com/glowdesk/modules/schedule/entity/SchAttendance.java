package com.glowdesk.modules.schedule.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sch_attendance")
public class SchAttendance extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private Long employeeId;
    private LocalDate workDate;
    private OffsetDateTime checkIn;
    private OffsetDateTime checkOut;
    private String status;
    private String remark;
}
