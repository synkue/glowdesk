package com.glowdesk.modules.crm.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.OffsetDateTime;

@Data
@TableName("crm_follow_up")
public class CrmFollowUp implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long customerId;
    private Long employeeId;
    private String followType;
    private String content;
    private String result;
    private OffsetDateTime nextFollowAt;
    private Long taskId;
    private OffsetDateTime createdAt;
}
