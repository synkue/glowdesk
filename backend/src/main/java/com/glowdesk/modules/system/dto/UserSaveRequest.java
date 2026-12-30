package com.glowdesk.modules.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class UserSaveRequest {
    @NotBlank(message = "请输入用户名")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,30}$", message = "用户名需为 3-30 位字母、数字或下划线")
    private String username;

    @Size(min = 8, max = 32, message = "密码长度需为 8-32 位")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码必须同时包含字母和数字")
    private String password;

    @Size(max = 50, message = "昵称过长")
    private String nickname;

    @Size(max = 20, message = "手机号过长")
    private String phone;

    @Size(max = 100, message = "邮箱过长")
    private String email;

    @Size(max = 10, message = "性别参数不正确")
    private String gender;

    private Long employeeId;

    @Min(value = 0, message = "状态参数不正确")
    @Max(value = 1, message = "状态参数不正确")
    private Integer status;

    private List<Long> roleIds;
    private List<Long> postIds;
    private List<Long> storeIds;
}
