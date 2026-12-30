package com.glowdesk.modules.crm.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("crm_customer")
public class CrmCustomer extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private String customerNo;
    private String name;
    private String phone;
    private String gender;
    private LocalDate birthday;
    private String source;
    private Long advisorId;
    private Long levelId;
    private String remark;
    private Integer status;
    private OffsetDateTime registerAt;
    private OffsetDateTime lastConsumeAt;
    private BigDecimal totalConsumeAmount;
    private Integer totalConsumeCount;
    private Integer points;
    private BigDecimal balance;
    @TableLogic
    private Boolean deleted;
}
