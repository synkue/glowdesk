package com.glowdesk.modules.crm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TagSaveRequest {
    @NotBlank(message = "请输入标签名称")
    @Size(max = 32, message = "标签名称过长")
    private String tagName;

    @Size(max = 20, message = "颜色值过长")
    private String color;
}
