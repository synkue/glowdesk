package com.glowdesk.modules.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class OrderSaveRequest {
    @NotNull(message = "请选择客户")
    private Long customerId;

    private Long storeId;
    private Long appointmentId;
    private Long couponUserId;

    @Min(value = 0, message = "积分不能为负")
    private Integer pointsUsed = 0;

    @DecimalMin(value = "0", message = "优惠金额不能为负")
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Size(max = 255, message = "改价原因过长")
    private String priceAdjustReason;

    @Size(max = 500, message = "备注过长")
    private String remark;

    private Boolean hold = false;

    @Valid
    @NotEmpty(message = "请添加订单项目")
    private List<Item> items;

    @Data
    public static class Item {
        @NotBlank(message = "请选择项目类型")
        private String itemType;

        @NotNull(message = "请选择项目")
        private Long itemId;

        @Min(value = 1, message = "数量至少为 1")
        private Integer quantity = 1;

        @Valid
        private List<Staff> staffs;
    }

    @Data
    public static class Staff {
        @NotNull(message = "请选择员工")
        private Long employeeId;

        @DecimalMin(value = "0", message = "分成比例不能为负")
        private BigDecimal shareRatio = BigDecimal.ONE;
    }
}
