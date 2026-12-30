package com.glowdesk.modules.ai.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.ai.dto.AiConfigSaveRequest;
import com.glowdesk.modules.ai.entity.AiCallLog;
import com.glowdesk.modules.ai.entity.AiConfig;
import com.glowdesk.modules.ai.entity.AiCustomerInsight;
import com.glowdesk.modules.ai.service.AiService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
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

@Tag(name = "AI 智能分析")
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @GetMapping("/overview")
    @PreAuthorize("hasAuthority('ai:view')")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(aiService.overview());
    }

    @GetMapping("/config")
    @PreAuthorize("hasAuthority('ai:view')")
    public ApiResponse<AiConfig> config() {
        return ApiResponse.ok(aiService.getConfig());
    }

    @PutMapping("/config")
    @PreAuthorize("hasAuthority('ai:config')")
    @OperLog(module = "AI 智能分析", operation = "修改 AI 配置")
    public ApiResponse<AiConfig> updateConfig(@Valid @RequestBody AiConfigSaveRequest request) {
        return ApiResponse.ok(aiService.updateConfig(request));
    }

    @PostMapping("/customers/{customerId}/insight")
    @PreAuthorize("hasAuthority('ai:analyze')")
    @OperLog(module = "AI 智能分析", operation = "客户流失分析")
    public ApiResponse<AiCustomerInsight> analyzeCustomer(@PathVariable Long customerId,
                                                          @RequestParam(defaultValue = "false") boolean llm) {
        return ApiResponse.ok(aiService.analyzeCustomer(customerId, llm));
    }

    @GetMapping("/customers/{customerId}/insight")
    @PreAuthorize("hasAuthority('ai:view')")
    public ApiResponse<AiCustomerInsight> customerInsight(@PathVariable Long customerId) {
        return ApiResponse.ok(aiService.getCustomerInsight(customerId));
    }

    @GetMapping("/churn-customers")
    @PreAuthorize("hasAuthority('ai:view')")
    public ApiResponse<List<Map<String, Object>>> churnCustomers(@RequestParam(required = false) Integer limit) {
        return ApiResponse.ok(aiService.churnCustomers(limit));
    }

    @GetMapping("/diagnosis")
    @PreAuthorize("hasAuthority('ai:analyze')")
    public ApiResponse<Map<String, Object>> diagnosis(@RequestParam(required = false) Boolean llm,
                                                      @RequestParam(required = false) Long storeId) {
        return ApiResponse.ok(aiService.diagnosis(llm, storeId));
    }

    @GetMapping("/call-logs")
    @PreAuthorize("hasAuthority('ai:view')")
    public ApiResponse<PageResult<AiCallLog>> callLogs(@RequestParam(required = false) String scene,
                                                       @RequestParam(required = false) String status,
                                                       @RequestParam(defaultValue = "1") long page,
                                                       @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(aiService.callLogPage(scene, status, page, size));
    }
}
