package com.glowdesk.modules.marketing.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "mkt_coupon", autoResultMap = true)
public class MktCoupon extends BaseEntity {
    private Long tenantId;
    private String name;
    /** FULL_REDUCTION 满减 / DISCOUNT 折扣 / CASH 代金券 */
    private String couponType;
    private BigDecimal thresholdAmount;
    private BigDecimal reduceAmount;
    /** 折扣百分比：90 表示 9 折（支付 90%） */
    private BigDecimal discountRate;
    private BigDecimal maxDiscount;
    /** ALL / SERVICE / GOODS / CATEGORY */
    private String scope;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Long> scopeIds;
    private Integer totalCount;
    private Integer issuedCount;
    private Integer usedCount;
    private Integer perUserLimit;
    private OffsetDateTime validFrom;
    private OffsetDateTime validTo;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Long> applicableStores;
    /** ALL / NEW / MEMBER / BIRTHDAY */
    private String applicableCustomer;
    private Boolean stackable;
    private Integer status;
    private String description;
    @TableLogic
    private Boolean deleted;
}
