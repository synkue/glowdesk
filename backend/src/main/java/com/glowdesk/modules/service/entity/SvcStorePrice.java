package com.glowdesk.modules.service.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("svc_store_price")
public class SvcStorePrice extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private Long serviceId;
    private BigDecimal standardPrice;
    private BigDecimal memberPrice;
    private Boolean enabled;
}
