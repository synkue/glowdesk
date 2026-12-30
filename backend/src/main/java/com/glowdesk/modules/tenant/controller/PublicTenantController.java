package com.glowdesk.modules.tenant.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.ratelimit.RateLimit;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.tenant.dto.TenantRegisterRequest;
import com.glowdesk.modules.tenant.entity.TenTenant;
import com.glowdesk.modules.tenant.service.TenantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@Tag(name = "公开接口")
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicTenantController {

    private final TenantService tenantService;

    @Operation(summary = "租户自助注册（待平台审核）")
    @PostMapping("/tenant-register")
    @RateLimit(key = "tenant-register", limit = 5, windowSeconds = 3600, byUser = false)
    public ApiResponse<Map<String, Object>> register(@Valid @RequestBody TenantRegisterRequest request) {
        TenTenant tenant = tenantService.registerTenant(request);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tenantId", tenant.getId());
        result.put("tenantCode", tenant.getTenantCode());
        result.put("tenantName", tenant.getName());
        result.put("status", tenant.getStatus());
        result.put("message", "注册成功，请等待平台审核通过后登录使用");
        return ApiResponse.ok(result);
    }

    @Operation(summary = "服务健康状态")
    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "UP");
        result.put("time", TimeUtils.now().toString());
        return ApiResponse.ok(result);
    }
}
