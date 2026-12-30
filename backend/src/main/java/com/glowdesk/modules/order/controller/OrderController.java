package com.glowdesk.modules.order.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.order.dto.OrderPayRequest;
import com.glowdesk.modules.order.dto.OrderSaveRequest;
import com.glowdesk.modules.order.service.OrderService;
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

@Tag(name = "收银与订单")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    @PreAuthorize("hasAuthority('order:list')")
    public ApiResponse<PageResult<Map<String, Object>>> page(@RequestParam(required = false) String status,
                                                             @RequestParam(required = false) Long storeId,
                                                             @RequestParam(required = false) Long customerId,
                                                             @RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                                                             @RequestParam(defaultValue = "1") long page,
                                                             @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(orderService.page(status, storeId, customerId, keyword, dateFrom, dateTo, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('order:list')")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(orderService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('order:cashier')")
    @OperLog(module = "收银订单", operation = "创建订单")
    public ApiResponse<Map<String, Object>> create(@Valid @RequestBody OrderSaveRequest request) {
        return ApiResponse.ok(orderService.create(request));
    }

    @PostMapping("/{id}/pay")
    @PreAuthorize("hasAuthority('order:cashier')")
    @OperLog(module = "收银订单", operation = "订单收款")
    public ApiResponse<Map<String, Object>> pay(@PathVariable Long id, @Valid @RequestBody OrderPayRequest request) {
        return ApiResponse.ok(orderService.pay(id, request));
    }

    @PostMapping("/{id}/release")
    @PreAuthorize("hasAuthority('order:cashier')")
    @OperLog(module = "收银订单", operation = "释放挂单")
    public ApiResponse<Map<String, Object>> release(@PathVariable Long id) {
        return ApiResponse.ok(orderService.releaseHold(id));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('order:cashier')")
    @OperLog(module = "收银订单", operation = "取消订单")
    public ApiResponse<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return ApiResponse.ok();
    }
}
