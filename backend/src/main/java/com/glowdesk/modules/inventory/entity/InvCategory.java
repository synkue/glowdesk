package com.glowdesk.modules.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("inv_category")
public class InvCategory extends BaseEntity {
    private Long tenantId;
    private String name;
    private Integer sortOrder;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
