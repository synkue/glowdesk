package com.glowdesk.modules.report.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.report.entity.RptDailySummary;
import com.glowdesk.modules.report.service.ReportService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@Tag(name = "报表与驾驶舱")
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('dashboard:view')")
    public ApiResponse<Map<String, Object>> dashboard(@RequestParam(required = false) Long storeId,
                                                      @RequestParam(required = false) Integer days) {
        return ApiResponse.ok(reportService.dashboard(storeId, days));
    }

    @GetMapping("/finance")
    @PreAuthorize("hasAuthority('finance:view')")
    public ApiResponse<Map<String, Object>> finance(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                                                    @RequestParam(required = false) Long storeId) {
        return ApiResponse.ok(reportService.financeReport(startDate, endDate, storeId));
    }

    @GetMapping("/daily")
    @PreAuthorize("hasAuthority('finance:view')")
    public ApiResponse<PageResult<RptDailySummary>> daily(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                                                          @RequestParam(required = false) Long storeId,
                                                          @RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(reportService.dailySummaries(dateFrom, dateTo, storeId, page, size));
    }

    @PostMapping("/refresh")
    @PreAuthorize("hasAuthority('finance:settle')")
    @OperLog(module = "财务报表", operation = "刷新日汇总")
    public ApiResponse<Map<String, Object>> refresh(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                                    @RequestParam(required = false) Long storeId) {
        if (storeId != null) {
            RptDailySummary s = reportService.refreshDaily(storeId, date == null ? LocalDate.now() : date);
            return ApiResponse.ok(Map.of("refreshed", s == null ? 0 : 1));
        }
        int n = reportService.refreshAllStores(date);
        return ApiResponse.ok(Map.of("refreshed", n));
    }
}
