package com.glowdesk.modules.member.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdjustCardRequest {
    /** 储值卡余额调整（正数增加，负数扣减） */
    @NotNull(message = "请输入调整金额")
    private BigDecimal amount = BigDecimal.ZERO;

    /** 次卡/套餐次数调整（正数增加，负数扣减） */
    private Integer timesDelta = 0;

    @Size(max = 255, message = "备注过长")
    private String remark;
}
