package com.glowdesk.modules.crm.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.crm.dto.CustomerSaveRequest;
import com.glowdesk.modules.crm.dto.FollowUpRequest;
import com.glowdesk.modules.crm.dto.TagSaveRequest;
import com.glowdesk.modules.crm.entity.CrmCustomerTag;
import com.glowdesk.modules.crm.service.CrmService;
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

@Tag(name = "客户 CRM")
@RestController
@RequestMapping("/api/crm")
@RequiredArgsConstructor
public class CrmController {

    private final CrmService crmService;

    @GetMapping("/customers")
    @PreAuthorize("hasAuthority('crm:customer:list')")
    public ApiResponse<PageResult<Map<String, Object>>> customers(@RequestParam(required = false) String keyword,
                                                                  @RequestParam(required = false) Long storeId,
                                                                  @RequestParam(required = false) Long advisorId,
                                                                  @RequestParam(required = false) Long levelId,
                                                                  @RequestParam(required = false) String source,
                                                                  @RequestParam(required = false) Integer status,
                                                                  @RequestParam(required = false) Long tagId,
                                                                  @RequestParam(defaultValue = "1") long page,
                                                                  @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(crmService.customerPage(keyword, storeId, advisorId, levelId, source, status, tagId, page, size));
    }

    @GetMapping("/customers/options")
    public ApiResponse<PageResult<Map<String, Object>>> customerOptions(@RequestParam(required = false) String keyword,
                                                                        @RequestParam(defaultValue = "1") long page,
                                                                        @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(crmService.customerPage(keyword, null, null, null, null, 1, null, page, Math.min(size, 50)));
    }

    @GetMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('crm:customer:view')")
    public ApiResponse<Map<String, Object>> customerDetail(@PathVariable Long id) {
        return ApiResponse.ok(crmService.customerDetail(id));
    }

    @PostMapping("/customers")
    @PreAuthorize("hasAuthority('crm:customer:add')")
    @OperLog(module = "客户管理", operation = "新增客户")
    public ApiResponse<Map<String, Object>> createCustomer(@Valid @RequestBody CustomerSaveRequest request) {
        return ApiResponse.ok(crmService.createCustomer(request));
    }

    @PutMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('crm:customer:edit')")
    @OperLog(module = "客户管理", operation = "编辑客户")
    public ApiResponse<Map<String, Object>> updateCustomer(@PathVariable Long id, @Valid @RequestBody CustomerSaveRequest request) {
        return ApiResponse.ok(crmService.updateCustomer(id, request));
    }

    @DeleteMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('crm:customer:delete')")
    @OperLog(module = "客户管理", operation = "删除客户")
    public ApiResponse<Void> deleteCustomer(@PathVariable Long id) {
        crmService.deleteCustomer(id);
        return ApiResponse.ok();
    }

    @GetMapping("/tags")
    public ApiResponse<List<CrmCustomerTag>> tags() {
        return ApiResponse.ok(crmService.tags());
    }

    @PostMapping("/tags")
    @PreAuthorize("hasAuthority('crm:customer:edit')")
    @OperLog(module = "客户管理", operation = "新增客户标签")
    public ApiResponse<CrmCustomerTag> createTag(@Valid @RequestBody TagSaveRequest request) {
        return ApiResponse.ok(crmService.createTag(request));
    }

    @DeleteMapping("/tags/{id}")
    @PreAuthorize("hasAuthority('crm:customer:edit')")
    @OperLog(module = "客户管理", operation = "删除客户标签")
    public ApiResponse<Void> deleteTag(@PathVariable Long id) {
        crmService.deleteTag(id);
        return ApiResponse.ok();
    }

    @GetMapping("/follow-ups")
    @PreAuthorize("hasAuthority('crm:followup:list')")
    public ApiResponse<PageResult<Map<String, Object>>> followUps(@RequestParam(required = false) Long customerId,
                                                                 @RequestParam(required = false) String followType,
                                                                 @RequestParam(required = false) String keyword,
                                                                 @RequestParam(defaultValue = "1") long page,
                                                                 @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(crmService.followUpPage(customerId, followType, keyword, page, size));
    }

    @PostMapping("/customers/{id}/follow-ups")
    @PreAuthorize("hasAuthority('crm:followup:add')")
    @OperLog(module = "客户回访", operation = "新增跟进记录")
    public ApiResponse<Map<String, Object>> addFollowUp(@PathVariable Long id, @Valid @RequestBody FollowUpRequest request) {
        return ApiResponse.ok(crmService.addFollowUp(id, request));
    }

    @GetMapping("/visit-tasks")
    @PreAuthorize("hasAuthority('crm:followup:list')")
    public ApiResponse<PageResult<Map<String, Object>>> visitTasks(@RequestParam(required = false) String status,
                                                                   @RequestParam(required = false) String taskType,
                                                                   @RequestParam(required = false) String keyword,
                                                                   @RequestParam(defaultValue = "1") long page,
                                                                   @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(crmService.visitTaskPage(status, taskType, keyword, page, size));
    }

    @PostMapping("/visit-tasks/{id}/complete")
    @PreAuthorize("hasAuthority('crm:followup:add')")
    @OperLog(module = "客户回访", operation = "完成回访任务")
    public ApiResponse<Map<String, Object>> completeTask(@PathVariable Long id, @Valid @RequestBody FollowUpRequest request) {
        return ApiResponse.ok(crmService.completeTask(id, request));
    }

    @PostMapping("/visit-tasks/{id}/cancel")
    @PreAuthorize("hasAuthority('crm:followup:edit')")
    @OperLog(module = "客户回访", operation = "取消回访任务")
    public ApiResponse<Void> cancelTask(@PathVariable Long id) {
        crmService.cancelTask(id);
        return ApiResponse.ok();
    }

    @PostMapping("/visit-tasks/generate")
    @PreAuthorize("hasAuthority('crm:followup:edit')")
    @OperLog(module = "客户回访", operation = "生成回访任务")
    public ApiResponse<Map<String, Object>> generateTasks() {
        return ApiResponse.ok(crmService.generateTasks());
    }
}
