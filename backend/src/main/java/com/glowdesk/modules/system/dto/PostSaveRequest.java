package com.glowdesk.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PostSaveRequest {
    @NotBlank(message = "请输入岗位编码")
    @Size(max = 32, message = "岗位编码过长")
    private String postCode;
    @NotBlank(message = "请输入岗位名称")
    @Size(max = 50, message = "岗位名称过长")
    private String postName;
    private Integer sortOrder;
    private Integer status;
    @Size(max = 255, message = "备注过长")
    private String remark;
}
