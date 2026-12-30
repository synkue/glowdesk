package com.glowdesk.modules.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.system.dto.ConfigSaveRequest;
import com.glowdesk.modules.system.dto.DeptSaveRequest;
import com.glowdesk.modules.system.dto.DictDataRequest;
import com.glowdesk.modules.system.dto.DictTypeRequest;
import com.glowdesk.modules.system.dto.PostSaveRequest;
import com.glowdesk.modules.system.entity.SysConfig;
import com.glowdesk.modules.system.entity.SysDept;
import com.glowdesk.modules.system.entity.SysDictData;
import com.glowdesk.modules.system.entity.SysDictType;
import com.glowdesk.modules.system.entity.SysFile;
import com.glowdesk.modules.system.entity.SysLoginLog;
import com.glowdesk.modules.system.entity.SysMenu;
import com.glowdesk.modules.system.entity.SysNotification;
import com.glowdesk.modules.system.entity.SysOperLog;
import com.glowdesk.modules.system.entity.SysPost;
import com.glowdesk.modules.system.mapper.SysMenuMapper;
import com.glowdesk.modules.system.service.NotificationService;
import com.glowdesk.modules.system.service.SystemConfigService;
import com.glowdesk.modules.system.service.SystemDictService;
import com.glowdesk.modules.system.service.SystemFileService;
import com.glowdesk.modules.system.service.SystemLogService;
import com.glowdesk.modules.system.service.SystemOrgService;
import com.glowdesk.tenant.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "系统管理-部门/岗位/字典/参数/菜单/日志/文件/通知")
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemConfigController {

    private final SystemOrgService orgService;
    private final SystemDictService dictService;
    private final SystemConfigService configService;
    private final SystemLogService logService;
    private final SystemFileService fileService;
    private final NotificationService notificationService;
    private final SysMenuMapper menuMapper;

    // ---------------- 部门 / 岗位 ----------------

    @GetMapping("/depts")
    @PreAuthorize("hasAuthority('system:dept:list')")
    public ApiResponse<List<SysDept>> deptTree() {
        return ApiResponse.ok(orgService.deptTree());
    }

    @PostMapping("/depts")
    @PreAuthorize("hasAuthority('system:dept:edit')")
    @OperLog(module = "部门管理", operation = "新增部门")
    public ApiResponse<SysDept> createDept(@Valid @RequestBody DeptSaveRequest request) {
        return ApiResponse.ok(orgService.saveDept(null, request));
    }

    @PutMapping("/depts/{id}")
    @PreAuthorize("hasAuthority('system:dept:edit')")
    @OperLog(module = "部门管理", operation = "修改部门")
    public ApiResponse<SysDept> updateDept(@PathVariable Long id, @Valid @RequestBody DeptSaveRequest request) {
        return ApiResponse.ok(orgService.saveDept(id, request));
    }

    @DeleteMapping("/depts/{id}")
    @PreAuthorize("hasAuthority('system:dept:edit')")
    @OperLog(module = "部门管理", operation = "删除部门")
    public ApiResponse<Void> deleteDept(@PathVariable Long id) {
        orgService.deleteDept(id);
        return ApiResponse.ok();
    }

    @GetMapping("/posts")
    @PreAuthorize("hasAuthority('system:dept:list')")
    public ApiResponse<List<SysPost>> posts(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(orgService.listPosts(keyword));
    }

    @GetMapping("/posts/options")
    public ApiResponse<List<Map<String, Object>>> postOptions() {
        return ApiResponse.ok(orgService.listPosts(null).stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("postName", p.getPostName());
            m.put("postCode", p.getPostCode());
            return m;
        }).toList());
    }

    @PostMapping("/posts")
    @PreAuthorize("hasAuthority('system:dept:edit')")
    @OperLog(module = "岗位管理", operation = "新增岗位")
    public ApiResponse<SysPost> createPost(@Valid @RequestBody PostSaveRequest request) {
        return ApiResponse.ok(orgService.savePost(null, request));
    }

    @PutMapping("/posts/{id}")
    @PreAuthorize("hasAuthority('system:dept:edit')")
    @OperLog(module = "岗位管理", operation = "修改岗位")
    public ApiResponse<SysPost> updatePost(@PathVariable Long id, @Valid @RequestBody PostSaveRequest request) {
        return ApiResponse.ok(orgService.savePost(id, request));
    }

    @DeleteMapping("/posts/{id}")
    @PreAuthorize("hasAuthority('system:dept:edit')")
    @OperLog(module = "岗位管理", operation = "删除岗位")
    public ApiResponse<Void> deletePost(@PathVariable Long id) {
        orgService.deletePost(id);
        return ApiResponse.ok();
    }

    // ---------------- 字典 ----------------

    @GetMapping("/dicts/all")
    public ApiResponse<Map<String, List<SysDictData>>> allDicts() {
        return ApiResponse.ok(dictService.all());
    }

    @GetMapping("/dicts/types")
    @PreAuthorize("hasAuthority('system:dict:list')")
    public ApiResponse<List<SysDictType>> dictTypes(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(dictService.types(keyword));
    }

    @GetMapping("/dicts/data")
    @PreAuthorize("hasAuthority('system:dict:list')")
    public ApiResponse<List<SysDictData>> dictData(@RequestParam(required = false) String dictType) {
        return ApiResponse.ok(dictService.dataList(dictType));
    }

    @PostMapping("/dicts/types")
    @PreAuthorize("hasAuthority('system:dict:edit')")
    @OperLog(module = "字典管理", operation = "新增字典类型")
    public ApiResponse<SysDictType> createDictType(@Valid @RequestBody DictTypeRequest request) {
        return ApiResponse.ok(dictService.saveType(null, request));
    }

    @PutMapping("/dicts/types/{id}")
    @PreAuthorize("hasAuthority('system:dict:edit')")
    @OperLog(module = "字典管理", operation = "修改字典类型")
    public ApiResponse<SysDictType> updateDictType(@PathVariable Long id, @Valid @RequestBody DictTypeRequest request) {
        return ApiResponse.ok(dictService.saveType(id, request));
    }

    @DeleteMapping("/dicts/types/{id}")
    @PreAuthorize("hasAuthority('system:dict:edit')")
    @OperLog(module = "字典管理", operation = "删除字典类型")
    public ApiResponse<Void> deleteDictType(@PathVariable Long id) {
        dictService.deleteType(id);
        return ApiResponse.ok();
    }

    @PostMapping("/dicts/data")
    @PreAuthorize("hasAuthority('system:dict:edit')")
    @OperLog(module = "字典管理", operation = "新增字典数据")
    public ApiResponse<SysDictData> createDictData(@Valid @RequestBody DictDataRequest request) {
        return ApiResponse.ok(dictService.saveData(null, request));
    }

    @PutMapping("/dicts/data/{id}")
    @PreAuthorize("hasAuthority('system:dict:edit')")
    @OperLog(module = "字典管理", operation = "修改字典数据")
    public ApiResponse<SysDictData> updateDictData(@PathVariable Long id, @Valid @RequestBody DictDataRequest request) {
        return ApiResponse.ok(dictService.saveData(id, request));
    }

    @DeleteMapping("/dicts/data/{id}")
    @PreAuthorize("hasAuthority('system:dict:edit')")
    @OperLog(module = "字典管理", operation = "删除字典数据")
    public ApiResponse<Void> deleteDictData(@PathVariable Long id) {
        dictService.deleteData(id);
        return ApiResponse.ok();
    }

    // ---------------- 系统参数 ----------------

    @GetMapping("/configs")
    @PreAuthorize("hasAuthority('system:dict:list')")
    public ApiResponse<List<SysConfig>> configs(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(configService.list(keyword));
    }

    @PostMapping("/configs")
    @PreAuthorize("hasAuthority('system:config:edit')")
    @OperLog(module = "系统参数", operation = "保存参数")
    public ApiResponse<SysConfig> saveConfig(@Valid @RequestBody ConfigSaveRequest request) {
        return ApiResponse.ok(configService.save(request));
    }

    @DeleteMapping("/configs/{id}")
    @PreAuthorize("hasAuthority('system:config:edit')")
    @OperLog(module = "系统参数", operation = "删除参数")
    public ApiResponse<Void> deleteConfig(@PathVariable Long id) {
        configService.delete(id);
        return ApiResponse.ok();
    }

    // ---------------- 菜单 ----------------

    @Operation(summary = "菜单树（租户角色授权用 / 平台菜单管理）")
    @GetMapping("/menus/tree")
    public ApiResponse<List<SysMenu>> menuTree(@RequestParam(defaultValue = "true") boolean withButtons) {
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>().orderByAsc(SysMenu::getSortOrder).orderByAsc(SysMenu::getId));
        boolean platform = TenantContext.isPlatformAdmin();
        List<SysMenu> filtered = new ArrayList<>();
        for (SysMenu m : all) {
            boolean platformMenu = (m.getPerms() != null && m.getPerms().startsWith("platform:")) || m.getId() <= 4;
            if (platform != platformMenu) {
                continue;
            }
            if (!withButtons && "BUTTON".equals(m.getMenuType())) {
                continue;
            }
            m.setChildren(new ArrayList<>());
            filtered.add(m);
        }
        Map<Long, SysMenu> map = new LinkedHashMap<>();
        filtered.stream().sorted(Comparator.comparing(SysMenu::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(SysMenu::getId)).forEach(m -> map.put(m.getId(), m));
        List<SysMenu> roots = new ArrayList<>();
        for (SysMenu m : map.values()) {
            Long pid = m.getParentId();
            if (pid != null && pid != 0 && map.containsKey(pid)) {
                map.get(pid).getChildren().add(m);
            } else {
                roots.add(m);
            }
        }
        return ApiResponse.ok(roots);
    }

    @PostMapping("/menus")
    @PreAuthorize("hasAuthority('ROLE_PLATFORM')")
    @OperLog(module = "菜单管理", operation = "新增菜单")
    public ApiResponse<SysMenu> createMenu(@RequestBody SysMenu menu) {
        validateMenu(menu);
        menu.setId(null);
        menu.setParentId(menu.getParentId() == null ? 0L : menu.getParentId());
        if (menu.getSortOrder() == null) {
            menu.setSortOrder(0);
        }
        if (menu.getVisible() == null) {
            menu.setVisible(true);
        }
        if (menu.getStatus() == null) {
            menu.setStatus(1);
        }
        menuMapper.insert(menu);
        return ApiResponse.ok(menu);
    }

    @PutMapping("/menus/{id}")
    @PreAuthorize("hasAuthority('ROLE_PLATFORM')")
    @OperLog(module = "菜单管理", operation = "修改菜单")
    public ApiResponse<SysMenu> updateMenu(@PathVariable Long id, @RequestBody SysMenu menu) {
        validateMenu(menu);
        SysMenu existing = menuMapper.selectById(id);
        if (existing == null) {
            throw BizException.notFound("菜单不存在");
        }
        menu.setId(id);
        if (menu.getParentId() == null) {
            menu.setParentId(0L);
        }
        menuMapper.updateById(menu);
        return ApiResponse.ok(menuMapper.selectById(id));
    }

    @DeleteMapping("/menus/{id}")
    @PreAuthorize("hasAuthority('ROLE_PLATFORM')")
    @OperLog(module = "菜单管理", operation = "删除菜单")
    public ApiResponse<Void> deleteMenu(@PathVariable Long id) {
        long children = menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>().eq(SysMenu::getParentId, id));
        if (children > 0) {
            throw BizException.badRequest("存在子菜单，无法删除");
        }
        menuMapper.deleteById(id);
        return ApiResponse.ok();
    }

    private void validateMenu(SysMenu menu) {
        if (!StringUtils.hasText(menu.getMenuName())) {
            throw BizException.badRequest("请输入菜单名称");
        }
        if (!List.of("DIR", "MENU", "BUTTON").contains(menu.getMenuType())) {
            throw BizException.badRequest("菜单类型不正确");
        }
    }

    // ---------------- 日志 ----------------

    @GetMapping("/logs/login")
    @PreAuthorize("hasAuthority('system:log:list')")
    public ApiResponse<PageResult<SysLoginLog>> loginLogs(@RequestParam(required = false) String keyword,
                                                          @RequestParam(required = false) String status,
                                                          @RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(logService.loginLogs(keyword, status, page, size));
    }

    @GetMapping("/logs/oper")
    @PreAuthorize("hasAuthority('system:log:list')")
    public ApiResponse<PageResult<SysOperLog>> operLogs(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) String module,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(logService.operLogs(keyword, status, module, page, size));
    }

    // ---------------- 文件 ----------------

    @GetMapping("/files")
    @PreAuthorize("hasAuthority('system:file:list')")
    public ApiResponse<PageResult<SysFile>> files(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String bizType,
                                                  @RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(fileService.page(keyword, bizType, page, size));
    }

    @PostMapping("/files/upload")
    @PreAuthorize("hasAuthority('system:file:upload')")
    @OperLog(module = "文件管理", operation = "上传文件")
    public ApiResponse<SysFile> upload(@RequestParam("file") MultipartFile file,
                                       @RequestParam(required = false) String bizType) {
        return ApiResponse.ok(fileService.upload(file, bizType));
    }

    @DeleteMapping("/files/{id}")
    @PreAuthorize("hasAuthority('system:file:upload')")
    @OperLog(module = "文件管理", operation = "删除文件")
    public ApiResponse<Void> deleteFile(@PathVariable Long id) {
        fileService.delete(id);
        return ApiResponse.ok();
    }

    // ---------------- 站内通知 ----------------

    @GetMapping("/notifications")
    public ApiResponse<Map<String, Object>> notifications() {
        return ApiResponse.ok(notificationService.list());
    }

    @PostMapping("/notifications/{id}/read")
    public ApiResponse<Void> markNotificationRead(@PathVariable Long id) {
        notificationService.markRead(id);
        return ApiResponse.ok();
    }

    @PostMapping("/notifications/read-all")
    public ApiResponse<Void> markAllNotificationsRead() {
        notificationService.markAllRead();
        return ApiResponse.ok();
    }
}
