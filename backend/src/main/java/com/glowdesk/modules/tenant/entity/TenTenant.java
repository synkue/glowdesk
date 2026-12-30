package com.glowdesk.modules.tenant.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "ten_tenant", autoResultMap = true)
public class TenTenant extends BaseEntity {
    private String tenantCode;
    private String name;
    private String industry;
    private String contactName;
    private String contactPhone;
    private Long planId;
    private OffsetDateTime planExpireAt;
    private String status;
    private Integer maxStores;
    private Integer maxEmployees;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> features;
    private String rejectReason;
    @TableLogic
    private Boolean deleted;
}
