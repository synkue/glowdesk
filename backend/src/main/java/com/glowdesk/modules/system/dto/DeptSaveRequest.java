package com.glowdesk.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DeptSaveRequest {
    private Long parentId;
    @NotBlank(message = "请输入部门名称")
    @Size(max = 64, message = "部门名称过长")
    private String deptName;
    @Size(max = 50, message = "负责人过长")
    private String leader;
    @Size(max = 20, message = "电话过长")
    private String phone;
    private Integer sortOrder;
    private Integer status;
}
