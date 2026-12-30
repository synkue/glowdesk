package com.glowdesk.modules.tenant.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.modules.system.entity.SysLoginLog;
import com.glowdesk.modules.system.entity.SysOperLog;
import com.glowdesk.modules.system.service.SystemLogService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "平台管理-日志")
@RestController
@RequestMapping("/api/platform/logs")
@RequiredArgsConstructor
public class PlatformLogController {

    private final SystemLogService logService;

    @GetMapping("/login")
    @PreAuthorize("hasAuthority('platform:log:list')")
    public ApiResponse<PageResult<SysLoginLog>> loginLogs(@RequestParam(required = false) String keyword,
                                                          @RequestParam(required = false) String status,
                                                          @RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(logService.loginLogs(keyword, status, page, size));
    }

    @GetMapping("/oper")
    @PreAuthorize("hasAuthority('platform:log:list')")
    public ApiResponse<PageResult<SysOperLog>> operLogs(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(logService.operLogs(keyword, status, null, page, size));
    }
}
