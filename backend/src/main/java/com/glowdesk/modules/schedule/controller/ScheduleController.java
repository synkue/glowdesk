package com.glowdesk.modules.schedule.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.schedule.dto.ApproveRequest;
import com.glowdesk.modules.schedule.dto.AttendanceSaveRequest;
import com.glowdesk.modules.schedule.dto.LeaveSaveRequest;
import com.glowdesk.modules.schedule.dto.ScheduleBatchRequest;
import com.glowdesk.modules.schedule.dto.ScheduleSaveRequest;
import com.glowdesk.modules.schedule.dto.ShiftChangeRequest;
import com.glowdesk.modules.schedule.entity.SchAttendance;
import com.glowdesk.modules.schedule.entity.SchLeave;
import com.glowdesk.modules.schedule.entity.SchSchedule;
import com.glowdesk.modules.schedule.entity.SchShiftChange;
import com.glowdesk.modules.schedule.service.ScheduleService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Tag(name = "排班管理")
@RestController
@RequestMapping("/api/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    @GetMapping
    @PreAuthorize("hasAuthority('schedule:list')")
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(required = false) Long storeId,
            @RequestParam(required = false) Long employeeId) {
        return ApiResponse.ok(scheduleService.list(start, end, storeId, employeeId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('schedule:edit')")
    @OperLog(module = "排班管理", operation = "保存排班")
    public ApiResponse<SchSchedule> save(@Valid @RequestBody ScheduleSaveRequest request) {
        return ApiResponse.ok(scheduleService.upsert(request));
    }

    @PostMapping("/batch")
    @PreAuthorize("hasAuthority('schedule:edit')")
    @OperLog(module = "排班管理", operation = "批量排班")
    public ApiResponse<Map<String, Object>> batch(@Valid @RequestBody ScheduleBatchRequest request) {
        return ApiResponse.ok(Map.of("count", scheduleService.batch(request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('schedule:edit')")
    @OperLog(module = "排班管理", operation = "删除排班")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        scheduleService.delete(id);
        return ApiResponse.ok();
    }

    @GetMapping("/leaves")
    @PreAuthorize("hasAuthority('schedule:list')")
    public ApiResponse<List<Map<String, Object>>> leaves(@RequestParam(required = false) String status,
                                                         @RequestParam(required = false) Long employeeId) {
        return ApiResponse.ok(scheduleService.leaves(status, employeeId));
    }

    @PostMapping("/leaves")
    @PreAuthorize("hasAuthority('schedule:leave')")
    @OperLog(module = "排班管理", operation = "请假申请")
    public ApiResponse<SchLeave> applyLeave(@Valid @RequestBody LeaveSaveRequest request) {
        return ApiResponse.ok(scheduleService.applyLeave(request));
    }

    @PostMapping("/leaves/{id}/approve")
    @PreAuthorize("hasAuthority('schedule:leave')")
    @OperLog(module = "排班管理", operation = "请假审批")
    public ApiResponse<SchLeave> approveLeave(@PathVariable Long id, @Valid @RequestBody ApproveRequest request) {
        return ApiResponse.ok(scheduleService.approveLeave(id, request.getApproved(), request.getRemark()));
    }

    @GetMapping("/attendance")
    @PreAuthorize("hasAuthority('schedule:list')")
    public ApiResponse<List<Map<String, Object>>> attendance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long employeeId) {
        return ApiResponse.ok(scheduleService.attendance(date, employeeId));
    }

    @PostMapping("/attendance")
    @PreAuthorize("hasAuthority('schedule:leave')")
    @OperLog(module = "排班管理", operation = "记录出勤")
    public ApiResponse<SchAttendance> saveAttendance(@Valid @RequestBody AttendanceSaveRequest request) {
        return ApiResponse.ok(scheduleService.saveAttendance(request));
    }

    @GetMapping("/shift-changes")
    @PreAuthorize("hasAuthority('schedule:list')")
    public ApiResponse<List<Map<String, Object>>> shiftChanges(@RequestParam(required = false) String status) {
        return ApiResponse.ok(scheduleService.shiftChanges(status));
    }

    @PostMapping("/shift-changes")
    @PreAuthorize("hasAuthority('schedule:leave')")
    @OperLog(module = "排班管理", operation = "调班申请")
    public ApiResponse<SchShiftChange> applyShiftChange(@Valid @RequestBody ShiftChangeRequest request) {
        return ApiResponse.ok(scheduleService.applyShiftChange(request));
    }

    @PostMapping("/shift-changes/{id}/approve")
    @PreAuthorize("hasAuthority('schedule:leave')")
    @OperLog(module = "排班管理", operation = "调班审批")
    public ApiResponse<SchShiftChange> approveShiftChange(@PathVariable Long id, @Valid @RequestBody ApproveRequest request) {
        return ApiResponse.ok(scheduleService.approveShiftChange(id, request.getApproved()));
    }
}
