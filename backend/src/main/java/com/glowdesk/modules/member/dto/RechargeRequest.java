package com.glowdesk.modules.member.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class RechargeRequest {
    /** 由路径参数 /api/member/cards/{id}/recharge 指定 */
    private Long cardId;

    @NotNull(message = "请输入充值金额")
    @DecimalMin(value = "0.01", message = "充值金额必须大于 0")
    private BigDecimal amount;

    @DecimalMin(value = "0", message = "赠送金额不能为负")
    private BigDecimal giftAmount;

    @Size(max = 20, message = "支付方式过长")
    private String payChannel;

    @Size(max = 100, message = "幂等键过长")
    private String idempotentKey;

    @Size(max = 255, message = "备注过长")
    private String remark;
}
