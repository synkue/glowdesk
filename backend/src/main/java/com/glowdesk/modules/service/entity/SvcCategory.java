package com.glowdesk.modules.service.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("svc_category")
public class SvcCategory extends BaseEntity {
    private Long tenantId;
    private String name;
    private Integer sortOrder;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
