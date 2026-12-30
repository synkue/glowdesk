package com.glowdesk.modules.service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ServiceSaveRequest {
    private Long categoryId;

    @NotBlank(message = "请输入项目名称")
    @Size(max = 100, message = "项目名称过长")
    private String name;

    @Size(max = 255, message = "图片地址过长")
    private String imageUrl;

    @NotNull(message = "请输入服务时长")
    @Min(value = 5, message = "服务时长至少 5 分钟")
    @Max(value = 600, message = "服务时长不能超过 600 分钟")
    private Integer durationMinutes;

    @NotNull(message = "请输入标准价格")
    @DecimalMin(value = "0", message = "标准价格不能为负")
    private BigDecimal standardPrice;

    @NotNull(message = "请输入会员价格")
    @DecimalMin(value = "0", message = "会员价格不能为负")
    private BigDecimal memberPrice;

    @Size(max = 1000, message = "项目介绍过长")
    private String description;

    private Integer sortOrder;
    private Integer status;
}
