package com.glowdesk.modules.member.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CardRefundRequest {
    @DecimalMin(value = "0", message = "退款金额不能为负")
    private BigDecimal amount;

    @Size(max = 255, message = "原因过长")
    private String reason;

    private Boolean closeCard = false;

    @Size(max = 100, message = "幂等键过长")
    private String idempotentKey;
}
