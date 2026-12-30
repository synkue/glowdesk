package com.glowdesk.modules.tenant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalTime;

@Data
public class StoreSaveRequest {
    @Size(max = 32, message = "门店编码过长")
    private String storeCode;

    @NotBlank(message = "请输入门店名称")
    @Size(max = 100, message = "门店名称过长")
    private String name;

    @Size(max = 30, message = "联系电话过长")
    private String phone;

    @Size(max = 255, message = "地址过长")
    private String address;

    private Long managerId;

    @Size(max = 20, message = "营业状态参数不正确")
    private String businessStatus;

    private LocalTime openTime;
    private LocalTime closeTime;

    @Size(max = 500, message = "门店简介过长")
    private String description;

    @Size(max = 255, message = "图片地址过长")
    private String imageUrl;

    private Integer status;
}
