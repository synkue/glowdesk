package com.glowdesk.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DictDataRequest {
    @NotBlank(message = "请选择字典类型")
    private String dictType;
    @NotBlank(message = "请输入字典标签")
    @Size(max = 64, message = "字典标签过长")
    private String dictLabel;
    @NotBlank(message = "请输入字典键值")
    @Size(max = 64, message = "字典键值过长")
    private String dictValue;
    private Integer sortOrder;
    @Size(max = 20, message = "标签样式过长")
    private String tagType;
    private Integer status;
    @Size(max = 255, message = "备注过长")
    private String remark;
}
