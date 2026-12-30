package com.glowdesk.modules.tenant.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ten_store")
public class TenStore extends BaseEntity {
    private Long tenantId;
    private String storeCode;
    private String name;
    private Boolean isHeadquarter;
    private String phone;
    private String address;
    private Long managerId;
    private String businessStatus;
    private LocalTime openTime;
    private LocalTime closeTime;
    private String description;
    private String imageUrl;
    private Integer status;
    @TableLogic
    private Boolean deleted;
}
