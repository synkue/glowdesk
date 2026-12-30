package com.glowdesk.modules.service.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.service.dto.ServiceSaveRequest;
import com.glowdesk.modules.service.dto.StorePricesRequest;
import com.glowdesk.modules.service.entity.SvcCategory;
import com.glowdesk.modules.service.entity.SvcService;
import com.glowdesk.modules.service.service.ServiceCatalogService;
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

@Tag(name = "服务项目管理")
@RestController
@RequestMapping("/api/services")
@RequiredArgsConstructor
public class ServiceController {

    private final ServiceCatalogService catalogService;

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('service:list')")
    public ApiResponse<List<SvcCategory>> categories() {
        return ApiResponse.ok(catalogService.categories());
    }

    @PostMapping("/categories")
    @PreAuthorize("hasAuthority('service:edit')")
    @OperLog(module = "服务项目", operation = "新增服务分类")
    public ApiResponse<SvcCategory> createCategory(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(catalogService.saveCategory(null, body));
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('service:edit')")
    @OperLog(module = "服务项目", operation = "修改服务分类")
    public ApiResponse<SvcCategory> updateCategory(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(catalogService.saveCategory(id, body));
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('service:edit')")
    @OperLog(module = "服务项目", operation = "删除服务分类")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        catalogService.deleteCategory(id);
        return ApiResponse.ok();
    }

    @GetMapping
    @PreAuthorize("hasAuthority('service:list')")
    public ApiResponse<PageResult<Map<String, Object>>> page(@RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) Long categoryId,
                                                             @RequestParam(required = false) Integer status,
                                                             @RequestParam(defaultValue = "1") long page,
                                                             @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(catalogService.page(keyword, categoryId, status, page, size));
    }

    @GetMapping("/options")
    public ApiResponse<List<Map<String, Object>>> options() {
        return ApiResponse.ok(catalogService.options());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('service:list')")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(catalogService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('service:edit')")
    @OperLog(module = "服务项目", operation = "新增服务项目")
    public ApiResponse<SvcService> create(@Valid @RequestBody ServiceSaveRequest request) {
        return ApiResponse.ok(catalogService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('service:edit')")
    @OperLog(module = "服务项目", operation = "修改服务项目")
    public ApiResponse<SvcService> update(@PathVariable Long id, @Valid @RequestBody ServiceSaveRequest request) {
        return ApiResponse.ok(catalogService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('service:edit')")
    @OperLog(module = "服务项目", operation = "删除服务项目")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        catalogService.delete(id);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/store-prices")
    @PreAuthorize("hasAuthority('service:edit')")
    @OperLog(module = "服务项目", operation = "设置门店差异价格")
    public ApiResponse<Void> saveStorePrices(@PathVariable Long id, @Valid @RequestBody StorePricesRequest request) {
        catalogService.saveStorePrices(id, request);
        return ApiResponse.ok();
    }
}
