package com.glowdesk.modules.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("inv_product")
public class InvProduct extends BaseEntity {
    private Long tenantId;
    private Long categoryId;
    private String name;
    private String skuCode;
    private String unit;
    private String spec;
    private java.math.BigDecimal costPrice;
    private java.math.BigDecimal retailPrice;
    private java.math.BigDecimal memberPrice;
    private String imageUrl;
    private String description;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
