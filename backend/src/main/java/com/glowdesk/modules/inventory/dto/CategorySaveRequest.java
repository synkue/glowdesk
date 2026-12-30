package com.glowdesk.modules.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategorySaveRequest {
    @NotBlank(message = "请输入分类名称")
    @Size(max = 50, message = "分类名称过长")
    private String name;

    private Integer sortOrder = 0;
    private Integer status = 1;
}
