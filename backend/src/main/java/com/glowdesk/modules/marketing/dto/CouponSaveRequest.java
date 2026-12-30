package com.glowdesk.modules.marketing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Data
public class CouponSaveRequest {
    @NotBlank(message = "请输入优惠券名称")
    @Size(max = 100, message = "名称过长")
    private String name;

    @NotBlank(message = "请选择优惠券类型")
    private String couponType;

    @DecimalMin(value = "0", message = "使用门槛不能为负")
    private BigDecimal thresholdAmount = BigDecimal.ZERO;

    @DecimalMin(value = "0", message = "优惠金额不能为负")
    private BigDecimal reduceAmount = BigDecimal.ZERO;

    @DecimalMin(value = "1", message = "折扣比例不正确")
    @jakarta.validation.constraints.DecimalMax(value = "99", message = "折扣比例需在 1-99 之间（如 88 表示 8.8 折）")
    private BigDecimal discountRate = new BigDecimal("100");

    private BigDecimal maxDiscount;

    private String scope = "ALL";
    private List<Long> scopeIds;

    @NotNull(message = "请输入发放总量")
    @Min(value = 1, message = "发放总量至少为 1")
    private Integer totalCount;

    @Min(value = 1, message = "每人限领至少 1 张")
    private Integer perUserLimit = 1;

    @NotNull(message = "请选择生效时间")
    private OffsetDateTime validFrom;

    @NotNull(message = "请选择失效时间")
    private OffsetDateTime validTo;

    private List<Long> applicableStores;
    private String applicableCustomer = "ALL";
    private Boolean stackable = false;
    private Integer status = 1;
    @Size(max = 500, message = "说明过长")
    private String description;
}
