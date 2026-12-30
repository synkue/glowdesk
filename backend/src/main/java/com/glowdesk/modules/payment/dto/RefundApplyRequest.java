package com.glowdesk.modules.payment.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class RefundApplyRequest {
    /** 退款金额；为空且 refundType=FULL 时默认全额退款 */
    private BigDecimal amount;

    /** FULL / PARTIAL，为空时自动判断 */
    @Size(max = 20, message = "退款类型过长")
    private String refundType;

    @Size(max = 255, message = "退款原因过长")
    private String reason;

    @Size(max = 100, message = "幂等键过长")
    private String idempotentKey;
}
