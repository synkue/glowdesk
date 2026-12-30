package com.glowdesk.modules.service.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("svc_service")
public class SvcService extends BaseEntity {
    private Long tenantId;
    private Long categoryId;
    private String name;
    private String imageUrl;
    private Integer durationMinutes;
    private BigDecimal standardPrice;
    private BigDecimal memberPrice;
    private String description;
    private Integer sortOrder;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
