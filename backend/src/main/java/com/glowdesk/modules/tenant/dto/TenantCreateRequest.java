package com.glowdesk.modules.tenant.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TenantCreateRequest {
    @Size(max = 32, message = "租户编码过长")
    private String tenantCode;

    @NotBlank(message = "请输入租户名称")
    @Size(max = 100, message = "租户名称过长")
    private String name;

    @Size(max = 50, message = "行业名称过长")
    private String industry;

    @Size(max = 50, message = "联系人过长")
    private String contactName;

    @Size(max = 20, message = "联系电话过长")
    private String contactPhone;

    @NotNull(message = "请选择套餐")
    private Long planId;

    @Min(value = 1, message = "购买月数至少为 1")
    @Max(value = 120, message = "购买月数过大")
    private Integer months = 12;

    @NotBlank(message = "请输入管理员账号")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,30}$", message = "管理员账号需为 3-30 位字母、数字或下划线")
    private String adminUsername;

    @NotBlank(message = "请输入管理员密码")
    @Size(min = 8, max = 32, message = "管理员密码长度需为 8-32 位")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "管理员密码必须同时包含字母和数字")
    private String adminPassword;

    @Size(max = 50, message = "管理员昵称过长")
    private String adminNickname;
}
