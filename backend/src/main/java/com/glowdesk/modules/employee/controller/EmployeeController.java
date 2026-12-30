package com.glowdesk.modules.employee.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.employee.dto.EmployeeSaveRequest;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.service.EmployeeService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "员工管理")
@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @GetMapping
    @PreAuthorize("hasAuthority('employee:list')")
    public ApiResponse<PageResult<Map<String, Object>>> page(@RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) Long storeId,
                                                             @RequestParam(required = false) Integer status,
                                                             @RequestParam(defaultValue = "1") long page,
                                                             @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(employeeService.page(keyword, storeId, status, page, size));
    }

    @GetMapping("/options")
    public ApiResponse<List<Map<String, Object>>> options(@RequestParam(required = false) Long storeId,
                                                          @RequestParam(required = false) Long serviceId) {
        return ApiResponse.ok(employeeService.options(storeId, serviceId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('employee:list')")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(employeeService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('employee:edit')")
    @OperLog(module = "员工管理", operation = "新增员工")
    public ApiResponse<EmpEmployee> create(@Valid @RequestBody EmployeeSaveRequest request) {
        return ApiResponse.ok(employeeService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('employee:edit')")
    @OperLog(module = "员工管理", operation = "修改员工")
    public ApiResponse<EmpEmployee> update(@PathVariable Long id, @Valid @RequestBody EmployeeSaveRequest request) {
        return ApiResponse.ok(employeeService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('employee:edit')")
    @OperLog(module = "员工管理", operation = "删除员工")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        employeeService.delete(id);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/services")
    @PreAuthorize("hasAuthority('employee:edit')")
    @OperLog(module = "员工管理", operation = "设置员工服务项目")
    public ApiResponse<Void> saveSkills(@PathVariable Long id, @RequestBody Map<String, List<Long>> body) {
        employeeService.saveSkills(id, body.get("serviceIds"));
        return ApiResponse.ok();
    }
}
