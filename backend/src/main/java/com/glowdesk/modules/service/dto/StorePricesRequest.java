package com.glowdesk.modules.service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class StorePricesRequest {
    @Valid
    @NotEmpty(message = "请提供门店价格")
    private List<Item> items;

    @Data
    public static class Item {
        @NotNull(message = "缺少门店 ID")
        private Long storeId;
        @NotNull(message = "请输入标准价格")
        @DecimalMin(value = "0", message = "标准价格不能为负")
        private BigDecimal standardPrice;
        @NotNull(message = "请输入会员价格")
        @DecimalMin(value = "0", message = "会员价格不能为负")
        private BigDecimal memberPrice;
        private Boolean enabled = true;
    }
}
