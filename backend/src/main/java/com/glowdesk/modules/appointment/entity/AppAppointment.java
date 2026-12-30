package com.glowdesk.modules.appointment.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_appointment")
public class AppAppointment extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private String appointmentNo;
    private Long customerId;
    private Long serviceId;
    private Long employeeId;
    private LocalDate appointDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String status;
    private String source;
    private String remark;
    private String cancelReason;
    private Long orderId;
    private Long createdBy;
    private OffsetDateTime confirmedAt;
    private OffsetDateTime arrivedAt;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private OffsetDateTime cancelledAt;
    @TableLogic
    private Boolean deleted;
}
