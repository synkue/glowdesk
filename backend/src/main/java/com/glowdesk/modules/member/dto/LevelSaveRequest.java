package com.glowdesk.modules.member.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class LevelSaveRequest {
    @NotBlank(message = "请输入等级名称")
    @Size(max = 50, message = "等级名称过长")
    private String levelName;

    @NotNull(message = "请输入等级排序")
    @Min(value = 1, message = "排序至少为 1")
    private Integer rank;

    @NotNull(message = "请输入会员折扣")
    @DecimalMin(value = "50", message = "折扣不能低于 50")
    @DecimalMax(value = "100", message = "折扣不能高于 100")
    private BigDecimal discount;

    @DecimalMin(value = "0", message = "积分倍率不能为负")
    private BigDecimal pointsRate = BigDecimal.ONE;

    @DecimalMin(value = "0", message = "升级门槛不能为负")
    private BigDecimal upgradeThreshold = BigDecimal.ZERO;

    @Size(max = 20, message = "颜色值过长")
    private String color;

    @Size(max = 500, message = "权益说明过长")
    private String benefits;

    private Integer status = 1;
}
