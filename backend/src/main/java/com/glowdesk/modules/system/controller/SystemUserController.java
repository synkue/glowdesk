package com.glowdesk.modules.system.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.system.dto.RoleSaveRequest;
import com.glowdesk.modules.system.dto.RoleVO;
import com.glowdesk.modules.system.dto.UserSaveRequest;
import com.glowdesk.modules.system.dto.UserVO;
import com.glowdesk.modules.system.service.SystemRoleService;
import com.glowdesk.modules.system.service.SystemUserService;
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

import java.util.List;
import java.util.Map;

@Tag(name = "系统管理-用户与角色")
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemUserController {

    private final SystemUserService userService;
    private final SystemRoleService roleService;

    @Operation(summary = "用户分页列表")
    @GetMapping("/users")
    @PreAuthorize("hasAuthority('system:user:list')")
    public ApiResponse<PageResult<UserVO>> users(@RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) Integer status,
                                                 @RequestParam(required = false) Long roleId,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(userService.page(keyword, status, roleId, page, size));
    }

    @Operation(summary = "用户下拉选项")
    @GetMapping("/users/options")
    public ApiResponse<List<Map<String, Object>>> userOptions() {
        return ApiResponse.ok(userService.options());
    }

    @Operation(summary = "新增用户")
    @PostMapping("/users")
    @PreAuthorize("hasAuthority('system:user:edit')")
    @OperLog(module = "用户管理", operation = "新增用户")
    public ApiResponse<UserVO> createUser(@Valid @RequestBody UserSaveRequest request) {
        return ApiResponse.ok(userService.create(request));
    }

    @Operation(summary = "修改用户")
    @PutMapping("/users/{id}")
    @PreAuthorize("hasAuthority('system:user:edit')")
    @OperLog(module = "用户管理", operation = "修改用户")
    public ApiResponse<UserVO> updateUser(@PathVariable Long id, @Valid @RequestBody UserSaveRequest request) {
        return ApiResponse.ok(userService.update(id, request));
    }

    @Operation(summary = "重置密码")
    @PutMapping("/users/{id}/password")
    @PreAuthorize("hasAuthority('system:user:edit')")
    @OperLog(module = "用户管理", operation = "重置密码")
    public ApiResponse<Void> resetPassword(@PathVariable Long id, @RequestBody Map<String, String> body) {
        userService.resetPassword(id, body.get("password"));
        return ApiResponse.ok();
    }

    @Operation(summary = "删除用户")
    @DeleteMapping("/users/{id}")
    @PreAuthorize("hasAuthority('system:user:edit')")
    @OperLog(module = "用户管理", operation = "删除用户")
    public ApiResponse<Void> deleteUser(@PathVariable Long id) {
        userService.delete(id);
        return ApiResponse.ok();
    }

    @Operation(summary = "角色列表")
    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('system:role:list','system:user:list')")
    public ApiResponse<List<RoleVO>> roles(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(roleService.list(keyword));
    }

    @Operation(summary = "角色下拉选项")
    @GetMapping("/roles/options")
    public ApiResponse<List<Map<String, Object>>> roleOptions() {
        return ApiResponse.ok(roleService.options());
    }

    @Operation(summary = "新增角色")
    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('system:role:edit')")
    @OperLog(module = "角色管理", operation = "新增角色")
    public ApiResponse<RoleVO> createRole(@Valid @RequestBody RoleSaveRequest request) {
        return ApiResponse.ok(roleService.create(request));
    }

    @Operation(summary = "修改角色")
    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('system:role:edit')")
    @OperLog(module = "角色管理", operation = "修改角色")
    public ApiResponse<RoleVO> updateRole(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest request) {
        return ApiResponse.ok(roleService.update(id, request));
    }

    @Operation(summary = "删除角色")
    @DeleteMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('system:role:edit')")
    @OperLog(module = "角色管理", operation = "删除角色")
    public ApiResponse<Void> deleteRole(@PathVariable Long id) {
        roleService.delete(id);
        return ApiResponse.ok();
    }
}
