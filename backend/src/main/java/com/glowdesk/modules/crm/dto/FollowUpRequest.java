package com.glowdesk.modules.crm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class FollowUpRequest {
    @Size(max = 20, message = "跟进方式参数不正确")
    private String followType;

    @NotBlank(message = "请输入跟进内容")
    @Size(max = 2000, message = "跟进内容过长")
    private String content;

    @Size(max = 30, message = "跟进结果过长")
    private String result;

    private OffsetDateTime nextFollowAt;
    private Long taskId;
}
