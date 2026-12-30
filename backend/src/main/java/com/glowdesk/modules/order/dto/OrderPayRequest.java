package com.glowdesk.modules.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class OrderPayRequest {
    @Size(max = 100, message = "幂等键过长")
    private String idempotentKey;

    @Valid
    @NotEmpty(message = "请添加支付明细")
    private List<Part> parts;

    @Data
    public static class Part {
        @NotBlank(message = "请选择支付方式")
        private String channel;

        @NotNull(message = "请输入支付金额")
        @DecimalMin(value = "0.01", message = "支付金额必须大于 0")
        private BigDecimal amount;

        private Long cardId;
        private Long orderItemId;
        private String channelTradeNo;
        private String remark;
    }
}
