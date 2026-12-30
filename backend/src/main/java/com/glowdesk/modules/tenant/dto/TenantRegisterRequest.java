package com.glowdesk.modules.tenant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TenantRegisterRequest {
    @NotBlank(message = "请输入门店/企业名称")
    @Size(max = 100, message = "名称过长")
    private String tenantName;

    @Size(max = 50, message = "行业名称过长")
    private String industry;

    @NotBlank(message = "请输入联系人")
    @Size(max = 50, message = "联系人过长")
    private String contactName;

    @NotBlank(message = "请输入联系电话")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请输入正确的手机号")
    private String contactPhone;

    @NotBlank(message = "请输入管理员账号")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,30}$", message = "管理员账号需为 3-30 位字母、数字或下划线")
    private String adminUsername;

    @NotBlank(message = "请输入管理员密码")
    @Size(min = 8, max = 32, message = "密码长度需为 8-32 位")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码必须同时包含字母和数字")
    private String adminPassword;
}
