package com.glowdesk.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DictTypeRequest {
    @NotBlank(message = "请输入字典名称")
    @Size(max = 64, message = "字典名称过长")
    private String dictName;

    @NotBlank(message = "请输入字典类型编码")
    @Pattern(regexp = "^[a-z][a-z0-9_]{1,63}$", message = "字典类型编码只能包含小写字母、数字和下划线")
    private String dictType;

    private Integer status;
    @Size(max = 255, message = "备注过长")
    private String remark;
}
