package com.glowdesk.modules.tenant.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class PlanSaveRequest {
    @NotBlank(message = "请输入套餐编码")
    @Size(max = 32, message = "套餐编码过长")
    private String planCode;

    @NotBlank(message = "请输入套餐名称")
    @Size(max = 64, message = "套餐名称过长")
    private String planName;

    @Size(max = 500, message = "描述过长")
    private String description;

    @NotNull(message = "请输入月付价格")
    @Min(value = 0, message = "价格不能为负")
    private BigDecimal priceMonthly;

    @NotNull(message = "请输入年付价格")
    @Min(value = 0, message = "价格不能为负")
    private BigDecimal priceYearly;

    @NotNull(message = "请输入最大门店数")
    @Min(value = 1, message = "至少 1 家门店")
    @Max(value = 1000, message = "门店数过大")
    private Integer maxStores;

    @NotNull(message = "请输入最大员工数")
    @Min(value = 1, message = "至少 1 名员工")
    @Max(value = 100000, message = "员工数过大")
    private Integer maxEmployees;

    private List<String> features;

    @Min(value = 0, message = "体验天数不能为负")
    private Integer trialDays;

    private Integer status;

    private Integer sortOrder;
}
