package com.glowdesk.modules.marketing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Data
public class ActivitySaveRequest {
    @NotBlank(message = "请输入活动名称")
    @Size(max = 100, message = "活动名称过长")
    private String name;

    @NotBlank(message = "请选择活动类型")
    private String activityType;

    @Size(max = 500, message = "活动说明过长")
    private String description;

    private Map<String, Object> ruleJson;

    @NotNull(message = "请选择开始时间")
    private OffsetDateTime startAt;

    @NotNull(message = "请选择结束时间")
    private OffsetDateTime endAt;

    private List<Long> applicableStores;
    private Integer status = 1;
}
