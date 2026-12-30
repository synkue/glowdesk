package com.glowdesk.modules.tenant.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.tenant.dto.StoreSaveRequest;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.service.StoreService;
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

@Tag(name = "门店管理")
@RestController
@RequestMapping("/api/stores")
@RequiredArgsConstructor
public class StoreController {

    private final StoreService storeService;

    @GetMapping
    @PreAuthorize("hasAuthority('store:list')")
    public ApiResponse<List<TenStore>> list(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(storeService.list(keyword));
    }

    @GetMapping("/options")
    public ApiResponse<List<Map<String, Object>>> options() {
        return ApiResponse.ok(storeService.options());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('store:list')")
    public ApiResponse<TenStore> detail(@PathVariable Long id) {
        return ApiResponse.ok(storeService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('store:edit')")
    @OperLog(module = "门店管理", operation = "新增门店")
    public ApiResponse<TenStore> create(@Valid @RequestBody StoreSaveRequest request) {
        return ApiResponse.ok(storeService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('store:edit')")
    @OperLog(module = "门店管理", operation = "修改门店")
    public ApiResponse<TenStore> update(@PathVariable Long id, @Valid @RequestBody StoreSaveRequest request) {
        return ApiResponse.ok(storeService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('store:edit')")
    @OperLog(module = "门店管理", operation = "删除门店")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        storeService.delete(id);
        return ApiResponse.ok();
    }
}
