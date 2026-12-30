package com.glowdesk.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class RoleSaveRequest {
    @NotBlank(message = "请输入角色编码")
    @Pattern(regexp = "^[A-Za-z0-9_]{2,30}$", message = "角色编码需为 2-30 位字母、数字或下划线")
    private String roleCode;

    @NotBlank(message = "请输入角色名称")
    @Size(max = 50, message = "角色名称过长")
    private String roleName;

    @Size(max = 255, message = "描述过长")
    private String description;

    @Pattern(regexp = "^(ALL|STORE|OWN)$", message = "数据范围只能是 ALL / STORE / OWN")
    private String dataScope;

    private Integer status;

    private List<Long> menuIds;
}
