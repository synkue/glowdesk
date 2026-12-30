package com.glowdesk.modules.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductSaveRequest {
    private Long categoryId;

    @NotBlank(message = "请输入商品名称")
    @Size(max = 100, message = "商品名称过长")
    private String name;

    @NotBlank(message = "请输入商品编码")
    @Size(max = 50, message = "商品编码过长")
    private String skuCode;

    @Size(max = 20, message = "单位过长")
    private String unit = "件";

    @Size(max = 80, message = "规格过长")
    private String spec;

    @DecimalMin(value = "0", message = "成本价不能为负")
    private BigDecimal costPrice = BigDecimal.ZERO;

    @DecimalMin(value = "0", message = "零售价不能为负")
    private BigDecimal retailPrice = BigDecimal.ZERO;

    @DecimalMin(value = "0", message = "会员价不能为负")
    private BigDecimal memberPrice = BigDecimal.ZERO;

    @Size(max = 255, message = "图片地址过长")
    private String imageUrl;

    @Size(max = 500, message = "描述过长")
    private String description;

    private Integer status = 1;
}
