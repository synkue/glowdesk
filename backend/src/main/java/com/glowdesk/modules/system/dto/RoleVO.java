package com.glowdesk.modules.system.dto;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;

@Data
public class RoleVO {
    private Long id;
    private Long tenantId;
    private String roleCode;
    private String roleName;
    private String description;
    private String dataScope;
    private Integer status;
    private OffsetDateTime createdAt;
    private List<Long> menuIds;
}
