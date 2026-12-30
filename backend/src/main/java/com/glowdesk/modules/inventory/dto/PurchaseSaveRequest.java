package com.glowdesk.modules.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class PurchaseSaveRequest {
    private Long storeId;
    private Long supplierId;

    @Size(max = 255, message = "备注过长")
    private String remark;

    @Valid
    @NotEmpty(message = "请添加采购商品")
    private List<Item> items;

    @Data
    public static class Item {
        @NotNull(message = "请选择商品")
        private Long productId;

        @NotNull(message = "请输入采购数量")
        @Min(value = 1, message = "采购数量至少为 1")
        private Integer quantity;

        @NotNull(message = "请输入采购单价")
        @DecimalMin(value = "0", message = "采购单价不能为负")
        private BigDecimal costPrice;
    }
}
