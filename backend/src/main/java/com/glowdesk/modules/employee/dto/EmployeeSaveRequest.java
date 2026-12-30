package com.glowdesk.modules.employee.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class EmployeeSaveRequest {
    private Long storeId;

    @Size(max = 32, message = "员工编号过长")
    private String employeeNo;

    @NotBlank(message = "请输入员工姓名")
    @Size(max = 50, message = "姓名过长")
    private String name;

    @Size(max = 10, message = "性别参数不正确")
    private String gender;

    @Size(max = 20, message = "手机号过长")
    private String phone;

    @Size(max = 50, message = "职位过长")
    private String position;

    @Size(max = 30, message = "级别过长")
    private String level;

    @Size(max = 255, message = "头像地址过长")
    private String avatar;

    @DecimalMin(value = "0", message = "底薪不能为负")
    private BigDecimal baseSalary;

    private LocalDate hireDate;

    @Size(max = 500, message = "备注过长")
    private String remark;

    private Integer status;
}
