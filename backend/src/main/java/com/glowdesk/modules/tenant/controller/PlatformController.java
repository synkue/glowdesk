package com.glowdesk.modules.tenant.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.tenant.dto.PlanSaveRequest;
import com.glowdesk.modules.tenant.dto.TenantApproveRequest;
import com.glowdesk.modules.tenant.dto.TenantCreateRequest;
import com.glowdesk.modules.tenant.dto.TenantRenewRequest;
import com.glowdesk.modules.tenant.dto.TenantStatusRequest;
import com.glowdesk.modules.tenant.dto.TenantVO;
import com.glowdesk.modules.tenant.entity.TenPlan;
import com.glowdesk.modules.tenant.entity.TenSubscription;
import com.glowdesk.modules.tenant.mapper.TenPlanMapper;
import com.glowdesk.modules.tenant.mapper.TenantStatsMapper;
import com.glowdesk.modules.tenant.service.PlatformService;
import com.glowdesk.modules.tenant.service.TenantService;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "平台管理")
@RestController
@RequestMapping("/api/platform")
@RequiredArgsConstructor
public class PlatformController {

    private final TenantService tenantService;
    private final PlatformService platformService;
    private final TenPlanMapper planMapper;
    private final TenantStatsMapper statsMapper;

    @Operation(summary = "平台经营概览")
    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('platform:dashboard:view')")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(platformService.dashboard());
    }

    @Operation(summary = "租户列表")
    @GetMapping("/tenants")
    @PreAuthorize("hasAuthority('platform:tenant:list')")
    public ApiResponse<PageResult<TenantVO>> tenants(@RequestParam(required = false) String keyword,
                                                     @RequestParam(required = false) String status,
                                                     @RequestParam(required = false) Long planId,
                                                     @RequestParam(defaultValue = "1") long page,
                                                     @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(tenantService.page(keyword, status, planId, page, size));
    }

    @Operation(summary = "租户详情")
    @GetMapping("/tenants/{id}")
    @PreAuthorize("hasAuthority('platform:tenant:list')")
    public ApiResponse<TenantVO> tenantDetail(@PathVariable Long id) {
        return ApiResponse.ok(tenantService.detail(id));
    }

    @Operation(summary = "租户订阅记录")
    @GetMapping("/tenants/{id}/subscriptions")
    @PreAuthorize("hasAuthority('platform:tenant:list')")
    public ApiResponse<List<TenSubscription>> subscriptions(@PathVariable Long id) {
        return ApiResponse.ok(tenantService.subscriptions(id));
    }

    @Operation(summary = "创建租户")
    @PostMapping("/tenants")
    @PreAuthorize("hasAuthority('platform:tenant:edit')")
    @OperLog(module = "租户管理", operation = "创建租户")
    public ApiResponse<TenantVO> createTenant(@Valid @RequestBody TenantCreateRequest request) {
        return ApiResponse.ok(tenantService.createTenant(request));
    }

    @Operation(summary = "修改租户信息")
    @PutMapping("/tenants/{id}")
    @PreAuthorize("hasAuthority('platform:tenant:edit')")
    @OperLog(module = "租户管理", operation = "修改租户信息")
    public ApiResponse<Void> updateTenant(@PathVariable Long id, @Valid @RequestBody TenantCreateRequest request) {
        tenantService.updateTenantInfo(id, request);
        return ApiResponse.ok();
    }

    @Operation(summary = "审核租户")
    @PostMapping("/tenants/{id}/approve")
    @PreAuthorize("hasAuthority('platform:tenant:edit')")
    @OperLog(module = "租户管理", operation = "审核租户")
    public ApiResponse<TenantVO> approve(@PathVariable Long id, @Valid @RequestBody TenantApproveRequest request) {
        return ApiResponse.ok(tenantService.approve(id, request));
    }

    @Operation(summary = "启用/禁用租户")
    @PostMapping("/tenants/{id}/status")
    @PreAuthorize("hasAuthority('platform:tenant:edit')")
    @OperLog(module = "租户管理", operation = "变更租户状态")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody TenantStatusRequest request) {
        tenantService.updateStatus(id, request.getStatus(), request.getReason());
        return ApiResponse.ok();
    }

    @Operation(summary = "租户续费/升级套餐")
    @PostMapping("/tenants/{id}/renew")
    @PreAuthorize("hasAuthority('platform:tenant:edit')")
    @OperLog(module = "租户管理", operation = "租户续费")
    public ApiResponse<TenantVO> renew(@PathVariable Long id, @Valid @RequestBody TenantRenewRequest request) {
        return ApiResponse.ok(tenantService.renew(id, request));
    }

    @Operation(summary = "套餐列表")
    @GetMapping("/plans")
    @PreAuthorize("hasAuthority('platform:plan:list')")
    public ApiResponse<List<TenPlan>> plans() {
        return ApiResponse.ok(planMapper.selectList(new LambdaQueryWrapper<TenPlan>()
                .orderByAsc(TenPlan::getSortOrder).orderByAsc(TenPlan::getId)));
    }

    @Operation(summary = "新增套餐")
    @PostMapping("/plans")
    @PreAuthorize("hasAuthority('platform:plan:edit')")
    @OperLog(module = "套餐管理", operation = "新增套餐")
    public ApiResponse<TenPlan> createPlan(@Valid @RequestBody PlanSaveRequest request) {
        long exists = planMapper.selectCount(new LambdaQueryWrapper<TenPlan>().eq(TenPlan::getPlanCode, request.getPlanCode()));
        if (exists > 0) {
            throw BizException.conflict("套餐编码已存在");
        }
        TenPlan plan = new TenPlan();
        applyPlan(plan, request);
        planMapper.insert(plan);
        return ApiResponse.ok(plan);
    }

    @Operation(summary = "修改套餐")
    @PutMapping("/plans/{id}")
    @PreAuthorize("hasAuthority('platform:plan:edit')")
    @OperLog(module = "套餐管理", operation = "修改套餐")
    public ApiResponse<TenPlan> updatePlan(@PathVariable Long id, @Valid @RequestBody PlanSaveRequest request) {
        TenPlan plan = planMapper.selectById(id);
        if (plan == null) {
            throw BizException.notFound("套餐不存在");
        }
        long exists = planMapper.selectCount(new LambdaQueryWrapper<TenPlan>()
                .eq(TenPlan::getPlanCode, request.getPlanCode()).ne(TenPlan::getId, id));
        if (exists > 0) {
            throw BizException.conflict("套餐编码已存在");
        }
        applyPlan(plan, request);
        planMapper.updateById(plan);
        return ApiResponse.ok(plan);
    }

    @Operation(summary = "删除套餐（未被租户使用时）")
    @DeleteMapping("/plans/{id}")
    @PreAuthorize("hasAuthority('platform:plan:edit')")
    @OperLog(module = "套餐管理", operation = "删除套餐")
    public ApiResponse<Void> deletePlan(@PathVariable Long id) {
        TenPlan plan = planMapper.selectById(id);
        if (plan == null) {
            throw BizException.notFound("套餐不存在");
        }
        long used = statsMapper.countTenantsByPlan(id);
        if (used > 0) {
            throw BizException.badRequest("该套餐已被 " + used + " 个租户使用，不能删除，可停用该套餐");
        }
        planMapper.deleteById(id);
        return ApiResponse.ok();
    }

    private void applyPlan(TenPlan plan, PlanSaveRequest req) {
        plan.setPlanCode(req.getPlanCode().trim().toUpperCase());
        plan.setPlanName(req.getPlanName().trim());
        plan.setDescription(req.getDescription());
        plan.setPriceMonthly(req.getPriceMonthly());
        plan.setPriceYearly(req.getPriceYearly());
        plan.setMaxStores(req.getMaxStores());
        plan.setMaxEmployees(req.getMaxEmployees());
        plan.setFeatures(req.getFeatures() == null ? List.of() : req.getFeatures());
        plan.setTrialDays(req.getTrialDays() == null ? 0 : req.getTrialDays());
        plan.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        plan.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
    }
}
