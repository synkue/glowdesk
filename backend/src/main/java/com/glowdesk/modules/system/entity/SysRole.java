package com.glowdesk.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role")
public class SysRole extends BaseEntity {

    private Long tenantId;
    private String roleCode;
    private String roleName;
    private String description;
    private String dataScope;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
