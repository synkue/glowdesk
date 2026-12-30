package com.glowdesk.modules.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("inv_supplier")
public class InvSupplier extends BaseEntity {
    private Long tenantId;
    private String name;
    private String contactName;
    private String phone;
    private String address;
    private String remark;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
