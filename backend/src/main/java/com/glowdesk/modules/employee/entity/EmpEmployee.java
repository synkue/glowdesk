package com.glowdesk.modules.employee.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.glowdesk.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("emp_employee")
public class EmpEmployee extends BaseEntity {
    private Long tenantId;
    private Long storeId;
    private String employeeNo;
    private String name;
    private String gender;
    private String phone;
    private String position;
    private String level;
    private String avatar;
    private BigDecimal baseSalary;
    private LocalDate hireDate;
    private Integer status;
    private String remark;
    @TableLogic
    private Boolean deleted;
}
