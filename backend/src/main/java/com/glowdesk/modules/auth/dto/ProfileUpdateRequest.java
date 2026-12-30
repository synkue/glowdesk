package com.glowdesk.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProfileUpdateRequest {
    @Size(max = 50, message = "昵称过长")
    private String nickname;
    @Size(max = 20, message = "手机号过长")
    private String phone;
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱过长")
    private String email;
    @Size(max = 10, message = "性别参数不正确")
    private String gender;
    @Size(max = 255, message = "头像地址过长")
    private String avatar;
}
