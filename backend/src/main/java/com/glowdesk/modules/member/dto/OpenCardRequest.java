package com.glowdesk.modules.member.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.List;

@Data
public class OpenCardRequest {
    @NotNull(message = "请选择客户")
    private Long customerId;

    @NotBlank(message = "请选择会员卡类型")
    private String cardType;

    @Size(max = 80, message = "卡名称过长")
    private String cardName;

    private Long storeId;

    private OffsetDateTime expireAt;

    @Size(max = 255, message = "备注过长")
    private String remark;

    @Valid
    private List<Item> items;

    @Data
    public static class Item {
        @NotNull(message = "请选择服务项目")
        private Long serviceId;

        @NotNull(message = "请输入次数")
        @Min(value = 1, message = "次数至少为 1")
        private Integer times;
    }
}
