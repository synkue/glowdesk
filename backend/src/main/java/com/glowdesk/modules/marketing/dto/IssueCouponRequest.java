package com.glowdesk.modules.marketing.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class IssueCouponRequest {
    @NotEmpty(message = "请选择要发放的客户")
    private List<Long> customerIds;
}
