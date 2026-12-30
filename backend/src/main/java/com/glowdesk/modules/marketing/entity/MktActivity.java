package com.glowdesk.modules.marketing.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "mkt_activity", autoResultMap = true)
public class MktActivity extends BaseEntity {
    private Long tenantId;
    private String name;
    /** FULL_REDUCTION / DISCOUNT / NEW_CUSTOMER / BIRTHDAY / RECHARGE_GIFT / PACKAGE_PROMO / POINTS_EXCHANGE */
    private String activityType;
    private String description;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> ruleJson;
    private OffsetDateTime startAt;
    private OffsetDateTime endAt;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Long> applicableStores;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
