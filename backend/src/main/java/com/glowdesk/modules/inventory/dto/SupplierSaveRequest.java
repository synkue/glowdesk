package com.glowdesk.modules.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SupplierSaveRequest {
    @NotBlank(message = "请输入供应商名称")
    @Size(max = 100, message = "供应商名称过长")
    private String name;

    @Size(max = 50, message = "联系人过长")
    private String contactName;

    @Size(max = 30, message = "联系电话过长")
    private String phone;

    @Size(max = 255, message = "地址过长")
    private String address;

    @Size(max = 255, message = "备注过长")
    private String remark;

    private Integer status = 1;
}
