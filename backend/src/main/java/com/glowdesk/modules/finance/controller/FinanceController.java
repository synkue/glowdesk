package com.glowdesk.modules.finance.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.employee.entity.EmpCommissionRule;
import com.glowdesk.modules.finance.dto.CommissionAdjustRequest;
import com.glowdesk.modules.finance.dto.CommissionRuleSaveRequest;
import com.glowdesk.modules.finance.entity.FinCommissionAdjust;
import com.glowdesk.modules.finance.entity.FinCommissionSettlement;
import com.glowdesk.modules.finance.entity.FinSettlement;
import com.glowdesk.modules.finance.service.FinanceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Tag(name = "业绩与财务")
@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
public class FinanceController {

    private final FinanceService financeService;

    // ---------- 提成规则 ----------

    @GetMapping("/commission-rules")
    @PreAuthorize("hasAuthority('commission:view')")
    public ApiResponse<PageResult<EmpCommissionRule>> rules(@RequestParam(required = false) String keyword,
                                                            @RequestParam(required = false) Long employeeId,
                                                            @RequestParam(required = false) Integer status,
                                                            @RequestParam(defaultValue = "1") long page,
                                                            @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(financeService.rulePage(keyword, employeeId, status, page, size));
    }

    @PostMapping("/commission-rules")
    @PreAuthorize("hasAuthority('commission:rule')")
    @OperLog(module = "业绩提成", operation = "新增提成规则")
    public ApiResponse<EmpCommissionRule> createRule(@Valid @RequestBody CommissionRuleSaveRequest request) {
        return ApiResponse.ok(financeService.saveRule(null, request));
    }

    @PutMapping("/commission-rules/{id}")
    @PreAuthorize("hasAuthority('commission:rule')")
    @OperLog(module = "业绩提成", operation = "修改提成规则")
    public ApiResponse<EmpCommissionRule> updateRule(@PathVariable Long id, @Valid @RequestBody CommissionRuleSaveRequest request) {
        return ApiResponse.ok(financeService.saveRule(id, request));
    }

    @DeleteMapping("/commission-rules/{id}")
    @PreAuthorize("hasAuthority('commission:rule')")
    @OperLog(module = "业绩提成", operation = "删除提成规则")
    public ApiResponse<Void> deleteRule(@PathVariable Long id) {
        financeService.deleteRule(id);
        return ApiResponse.ok();
    }

    // ---------- 提成流水 / 业绩 ----------

    @GetMapping("/commissions")
    @PreAuthorize("hasAuthority('commission:view')")
    public ApiResponse<PageResult<Map<String, Object>>> commissions(@RequestParam(required = false) Long employeeId,
                                                                    @RequestParam(required = false) String status,
                                                                    @RequestParam(required = false) Long storeId,
                                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
                                                                    @RequestParam(defaultValue = "1") long page,
                                                                    @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(financeService.recordPage(employeeId, status, storeId, dateFrom, dateTo, page, size));
    }

    @GetMapping("/performance")
    @PreAuthorize("hasAuthority('commission:view')")
    public ApiResponse<Map<String, Object>> performance(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                                                        @RequestParam(required = false) Long storeId) {
        return ApiResponse.ok(financeService.performance(startDate, endDate, storeId));
    }

    @PostMapping("/commissions/adjust")
    @PreAuthorize("hasAuthority('commission:rule')")
    @OperLog(module = "业绩提成", operation = "手工调整提成")
    public ApiResponse<FinCommissionAdjust> addAdjust(@Valid @RequestBody CommissionAdjustRequest request) {
        return ApiResponse.ok(financeService.addAdjust(request));
    }

    @GetMapping("/adjusts")
    @PreAuthorize("hasAuthority('commission:view')")
    public ApiResponse<PageResult<Map<String, Object>>> adjusts(@RequestParam(required = false) Long employeeId,
                                                                @RequestParam(defaultValue = "1") long page,
                                                                @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(financeService.adjustPage(employeeId, page, size));
    }

    // ---------- 提成结算 ----------

    @GetMapping("/settlements")
    @PreAuthorize("hasAuthority('commission:settle')")
    public ApiResponse<PageResult<Map<String, Object>>> settlements(@RequestParam(required = false) String settleMonth,
                                                                    @RequestParam(required = false) Long employeeId,
                                                                    @RequestParam(required = false) String status,
                                                                    @RequestParam(defaultValue = "1") long page,
                                                                    @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(financeService.settlementPage(settleMonth, employeeId, status, page, size));
    }

    @GetMapping("/settlements/{id}")
    @PreAuthorize("hasAuthority('commission:settle')")
    public ApiResponse<Map<String, Object>> settlementDetail(@PathVariable Long id) {
        return ApiResponse.ok(financeService.settlementDetail(id));
    }

    @PostMapping("/settlements/generate")
    @PreAuthorize("hasAuthority('commission:settle')")
    @OperLog(module = "业绩提成", operation = "生成提成结算单")
    public ApiResponse<List<FinCommissionSettlement>> generateSettlements(@RequestParam(required = false) String settleMonth) {
        return ApiResponse.ok(financeService.generateSettlements(settleMonth));
    }

    @PostMapping("/settlements/{id}/approve")
    @PreAuthorize("hasAuthority('commission:approve')")
    @OperLog(module = "业绩提成", operation = "审核提成结算单")
    public ApiResponse<FinCommissionSettlement> approveSettlement(@PathVariable Long id) {
        return ApiResponse.ok(financeService.approveSettlement(id));
    }

    @PostMapping("/settlements/{id}/pay")
    @PreAuthorize("hasAuthority('commission:settle')")
    @OperLog(module = "业绩提成", operation = "发放提成")
    public ApiResponse<FinCommissionSettlement> paySettlement(@PathVariable Long id) {
        return ApiResponse.ok(financeService.paySettlement(id));
    }

    // ---------- 门店日结 / 月结 ----------

    @GetMapping("/statements")
    @PreAuthorize("hasAuthority('finance:view')")
    public ApiResponse<PageResult<FinSettlement>> statements(@RequestParam(required = false) String settleType,
                                                             @RequestParam(required = false) String period,
                                                             @RequestParam(required = false) Long storeId,
                                                             @RequestParam(defaultValue = "1") long page,
                                                             @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(financeService.financeSettlementPage(settleType, period, storeId, page, size));
    }

    @PostMapping("/statements/generate")
    @PreAuthorize("hasAuthority('finance:settle')")
    @OperLog(module = "财务报表", operation = "生成日结/月结单")
    public ApiResponse<List<FinSettlement>> generateStatements(@RequestParam(required = false) String settleType,
                                                               @RequestParam(required = false) String period) {
        return ApiResponse.ok(financeService.generateFinanceSettlement(settleType, period));
    }
}
