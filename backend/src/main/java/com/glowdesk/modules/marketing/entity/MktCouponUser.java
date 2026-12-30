package com.glowdesk.modules.marketing.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.OffsetDateTime;

@Data
@TableName("mkt_coupon_user")
public class MktCouponUser implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long customerId;
    private Long couponId;
    private String couponCode;
    /** UNUSED / USED / EXPIRED */
    private String status;
    private OffsetDateTime receivedAt;
    private OffsetDateTime expireAt;
    private OffsetDateTime usedAt;
    private Long orderId;
}
