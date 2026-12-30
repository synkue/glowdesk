package com.glowdesk.modules.marketing.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.marketing.dto.ActivitySaveRequest;
import com.glowdesk.modules.marketing.dto.CouponSaveRequest;
import com.glowdesk.modules.marketing.dto.IssueCouponRequest;
import com.glowdesk.modules.marketing.entity.MktActivity;
import com.glowdesk.modules.marketing.entity.MktCoupon;
import com.glowdesk.modules.marketing.service.MarketingService;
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

import java.util.List;
import java.util.Map;

@Tag(name = "营销管理")
@RestController
@RequestMapping("/api/marketing")
@RequiredArgsConstructor
public class MarketingController {

    private final MarketingService marketingService;

    @GetMapping("/coupons")
    @PreAuthorize("hasAuthority('marketing:list')")
    public ApiResponse<PageResult<Map<String, Object>>> coupons(@RequestParam(required = false) String keyword,
                                                                @RequestParam(required = false) String couponType,
                                                                @RequestParam(required = false) Integer status,
                                                                @RequestParam(defaultValue = "1") long page,
                                                                @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(marketingService.couponPage(keyword, couponType, status, page, size));
    }

    @PostMapping("/coupons")
    @PreAuthorize("hasAuthority('marketing:edit')")
    @OperLog(module = "营销管理", operation = "新增优惠券")
    public ApiResponse<MktCoupon> createCoupon(@Valid @RequestBody CouponSaveRequest request) {
        return ApiResponse.ok(marketingService.saveCoupon(null, request));
    }

    @PutMapping("/coupons/{id}")
    @PreAuthorize("hasAuthority('marketing:edit')")
    @OperLog(module = "营销管理", operation = "修改优惠券")
    public ApiResponse<MktCoupon> updateCoupon(@PathVariable Long id, @Valid @RequestBody CouponSaveRequest request) {
        return ApiResponse.ok(marketingService.saveCoupon(id, request));
    }

    @DeleteMapping("/coupons/{id}")
    @PreAuthorize("hasAuthority('marketing:edit')")
    @OperLog(module = "营销管理", operation = "删除优惠券")
    public ApiResponse<Void> deleteCoupon(@PathVariable Long id) {
        marketingService.deleteCoupon(id);
        return ApiResponse.ok();
    }

    @PostMapping("/coupons/{id}/issue")
    @PreAuthorize("hasAuthority('marketing:issue')")
    @OperLog(module = "营销管理", operation = "发放优惠券")
    public ApiResponse<Map<String, Object>> issue(@PathVariable Long id, @Valid @RequestBody IssueCouponRequest request) {
        return ApiResponse.ok(marketingService.issueCoupon(id, request.getCustomerIds()));
    }

    @GetMapping("/coupons/users")
    @PreAuthorize("hasAuthority('marketing:list')")
    public ApiResponse<PageResult<Map<String, Object>>> couponUsers(@RequestParam(required = false) Long customerId,
                                                                    @RequestParam(required = false) String status,
                                                                    @RequestParam(required = false) String keyword,
                                                                    @RequestParam(defaultValue = "1") long page,
                                                                    @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(marketingService.couponUserPage(customerId, status, keyword, page, size));
    }

    @GetMapping("/coupons/available")
    public ApiResponse<List<Map<String, Object>>> available(@RequestParam Long customerId) {
        return ApiResponse.ok(marketingService.availableCoupons(customerId));
    }

    @GetMapping("/activities")
    @PreAuthorize("hasAuthority('marketing:list')")
    public ApiResponse<PageResult<MktActivity>> activities(@RequestParam(required = false) String keyword,
                                                           @RequestParam(required = false) String activityType,
                                                           @RequestParam(required = false) Integer status,
                                                           @RequestParam(defaultValue = "1") long page,
                                                           @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(marketingService.activityPage(keyword, activityType, status, page, size));
    }

    @PostMapping("/activities")
    @PreAuthorize("hasAuthority('marketing:edit')")
    @OperLog(module = "营销管理", operation = "新增营销活动")
    public ApiResponse<MktActivity> createActivity(@Valid @RequestBody ActivitySaveRequest request) {
        return ApiResponse.ok(marketingService.saveActivity(null, request));
    }

    @PutMapping("/activities/{id}")
    @PreAuthorize("hasAuthority('marketing:edit')")
    @OperLog(module = "营销管理", operation = "修改营销活动")
    public ApiResponse<MktActivity> updateActivity(@PathVariable Long id, @Valid @RequestBody ActivitySaveRequest request) {
        return ApiResponse.ok(marketingService.saveActivity(id, request));
    }

    @DeleteMapping("/activities/{id}")
    @PreAuthorize("hasAuthority('marketing:edit')")
    @OperLog(module = "营销管理", operation = "删除营销活动")
    public ApiResponse<Void> deleteActivity(@PathVariable Long id) {
        marketingService.deleteActivity(id);
        return ApiResponse.ok();
    }

    @GetMapping("/activities/records")
    @PreAuthorize("hasAuthority('marketing:list')")
    public ApiResponse<PageResult<Map<String, Object>>> activityRecords(@RequestParam(required = false) Long activityId,
                                                                        @RequestParam(defaultValue = "1") long page,
                                                                        @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(marketingService.activityRecords(activityId, page, size));
    }
}
