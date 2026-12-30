package com.glowdesk.modules.appointment.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.appointment.dto.AppointmentSaveRequest;
import com.glowdesk.modules.appointment.dto.AppointmentStatusRequest;
import com.glowdesk.modules.appointment.service.AppointmentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@Tag(name = "预约管理")
@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;

    @GetMapping
    @PreAuthorize("hasAuthority('appointment:list')")
    public ApiResponse<PageResult<Map<String, Object>>> page(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) Long storeId,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(appointmentService.page(date, dateFrom, dateTo, storeId, employeeId, customerId, status, keyword, page, size));
    }

    @GetMapping("/calendar")
    @PreAuthorize("hasAuthority('appointment:list')")
    public ApiResponse<Map<String, Object>> calendar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long storeId,
            @RequestParam(required = false) Long employeeId) {
        return ApiResponse.ok(appointmentService.calendar(date, storeId, employeeId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('appointment:list')")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(appointmentService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('appointment:add')")
    @OperLog(module = "预约管理", operation = "新建预约")
    public ApiResponse<Map<String, Object>> create(@Valid @RequestBody AppointmentSaveRequest request) {
        return ApiResponse.ok(appointmentService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('appointment:edit')")
    @OperLog(module = "预约管理", operation = "修改预约")
    public ApiResponse<Map<String, Object>> update(@PathVariable Long id, @Valid @RequestBody AppointmentSaveRequest request) {
        return ApiResponse.ok(appointmentService.update(id, request));
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasAuthority('appointment:status')")
    @OperLog(module = "预约管理", operation = "预约状态流转")
    public ApiResponse<Map<String, Object>> changeStatus(@PathVariable Long id, @Valid @RequestBody AppointmentStatusRequest request) {
        return ApiResponse.ok(appointmentService.changeStatus(id, request.getStatus(), request.getReason()));
    }
}
