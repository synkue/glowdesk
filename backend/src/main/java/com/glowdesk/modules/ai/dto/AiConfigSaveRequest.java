package com.glowdesk.modules.ai.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AiConfigSaveRequest {
    @Size(max = 30, message = "服务商过长")
    private String provider = "OPENAI_COMPATIBLE";

    @NotBlank(message = "请输入 Base URL")
    @Size(max = 255, message = "Base URL 过长")
    private String baseUrl = "https://api.deepseek.com/v1";

    @NotBlank(message = "请输入模型名称")
    @Size(max = 80, message = "模型名称过长")
    private String model = "deepseek-chat";

    @Size(max = 80, message = "环境变量名过长")
    private String apiKeyEnv = "GLOWDESK_AI_API_KEY";

    private Integer timeoutMs = 30000;

    @DecimalMin(value = "0", message = "输入价格不能为负")
    private BigDecimal inputPricePer1k = BigDecimal.ZERO;

    @DecimalMin(value = "0", message = "输出价格不能为负")
    private BigDecimal outputPricePer1k = BigDecimal.ZERO;

    private Boolean enabled = false;
}
