package com.glowdesk.modules.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StockAdjustRequest {
    private Long storeId;

    @NotNull(message = "请选择商品")
    private Long productId;

    @NotNull(message = "请输入调整数量")
    private Integer quantityChange;

    @Size(max = 255, message = "备注过长")
    private String remark;
}
