package com.glowdesk.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_post")
public class SysPost extends BaseEntity {
    private Long tenantId;
    private String postCode;
    private String postName;
    private Integer sortOrder;
    private Integer status;
    private String remark;
    @TableLogic
    private Boolean deleted;
}
