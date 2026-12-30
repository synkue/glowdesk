package com.glowdesk.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ConfigSaveRequest {
    @NotBlank(message = "请输入参数键")
    @Size(max = 100, message = "参数键过长")
    private String configKey;

    @NotBlank(message = "请输入参数值")
    @Size(max = 500, message = "参数值过长")
    private String configValue;

    @Size(max = 100, message = "参数名称过长")
    private String configName;

    @Size(max = 255, message = "备注过长")
    private String remark;
}
