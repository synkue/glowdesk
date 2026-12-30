package com.glowdesk.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_dept")
public class SysDept extends BaseEntity {
    private Long tenantId;
    private Long parentId;
    private String deptName;
    private String leader;
    private String phone;
    private Integer sortOrder;
    private Integer status;
    @TableLogic
    private Boolean deleted;

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private java.util.List<SysDept> children = new java.util.ArrayList<>();
}
