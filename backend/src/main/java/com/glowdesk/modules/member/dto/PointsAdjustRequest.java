package com.glowdesk.modules.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PointsAdjustRequest {
    @NotNull(message = "请输入积分变动值")
    private Integer changeAmount;

    @NotBlank(message = "请选择变动类型")
    private String bizType;

    @Size(max = 255, message = "备注过长")
    private String remark;
}
