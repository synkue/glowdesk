package com.glowdesk.modules.crm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class CustomerSaveRequest {
    private Long storeId;

    @NotBlank(message = "请输入客户姓名")
    @Size(max = 50, message = "姓名过长")
    private String name;

    @NotBlank(message = "请输入手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请输入正确的 11 位手机号")
    private String phone;

    @Size(max = 10, message = "性别参数不正确")
    private String gender;

    private LocalDate birthday;

    @Size(max = 30, message = "来源参数不正确")
    private String source;

    private Long advisorId;
    private Long levelId;

    @Size(max = 500, message = "备注过长")
    private String remark;

    private List<Long> tagIds;
    private Integer status;
}
