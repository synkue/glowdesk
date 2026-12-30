package com.glowdesk.modules.payment.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.payment.dto.RefundApplyRequest;
import com.glowdesk.modules.payment.dto.RefundAuditRequest;
import com.glowdesk.modules.payment.service.RefundService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@Tag(name = "退款管理")
@RestController
@RequestMapping("/api/refunds")
@RequiredArgsConstructor
public class RefundController {

    private final RefundService refundService;

    @GetMapping
    @PreAuthorize("hasAuthority('refund:list')")
    public ApiResponse<PageResult<Map<String, Object>>> page(@RequestParam(required = false) String status,
                                                             @RequestParam(required = false) Long orderId,
                                                             @RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                                                             @RequestParam(defaultValue = "1") long page,
                                                             @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(refundService.page(status, orderId, keyword, dateFrom, dateTo, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('refund:list')")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(refundService.detail(id));
    }

    @PostMapping("/apply")
    @PreAuthorize("hasAuthority('refund:apply')")
    @OperLog(module = "退款管理", operation = "申请退款")
    public ApiResponse<Map<String, Object>> apply(@RequestParam Long orderId, @Valid @RequestBody RefundApplyRequest request) {
        return ApiResponse.ok(refundService.apply(orderId, request));
    }

    @PostMapping("/{id}/audit")
    @PreAuthorize("hasAuthority('refund:audit')")
    @OperLog(module = "退款管理", operation = "审核退款")
    public ApiResponse<Map<String, Object>> audit(@PathVariable Long id, @Valid @RequestBody RefundAuditRequest request) {
        return ApiResponse.ok(refundService.audit(id, request));
    }
}
