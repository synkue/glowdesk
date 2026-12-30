package com.glowdesk.modules.crm.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("crm_visit_task")
public class CrmVisitTask extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private Long customerId;
    private String taskType;
    private LocalDate dueDate;
    private String status;
    private Long assigneeId;
    private Long orderId;
    private Long cardId;
    private OffsetDateTime completedAt;
    private String result;
    private Long followUpId;
}
