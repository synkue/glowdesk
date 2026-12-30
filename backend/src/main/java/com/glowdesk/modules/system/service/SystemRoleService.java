package com.glowdesk.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.auth.service.AuthContextService;
import com.glowdesk.modules.system.dto.RoleSaveRequest;
import com.glowdesk.modules.system.dto.RoleVO;
import com.glowdesk.modules.system.entity.SysMenu;
import com.glowdesk.modules.system.entity.SysRole;
import com.glowdesk.modules.system.entity.SysRoleMenu;
import com.glowdesk.modules.system.entity.SysUserRole;
import com.glowdesk.modules.system.mapper.SysMenuMapper;
import com.glowdesk.modules.system.mapper.SysRoleMapper;
import com.glowdesk.modules.system.mapper.SysRoleMenuMapper;
import com.glowdesk.modules.system.mapper.SysUserRoleMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SystemRoleService {

    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;
    private final AuthContextService authContextService;

    public List<RoleVO> list(String keyword) {
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysRole::getRoleName, keyword).or().like(SysRole::getRoleCode, keyword))
                .orderByAsc(SysRole::getId));
        Map<Long, List<Long>> menuIdsByRole = roleMenuMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(SysRoleMenu::getRoleId, Collectors.mapping(SysRoleMenu::getMenuId, Collectors.toList())));
        return roles.stream().map(r -> toVO(r, menuIdsByRole.getOrDefault(r.getId(), List.of()))).toList();
    }

    public List<Map<String, Object>> options() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>().eq(SysRole::getStatus, 1).orderByAsc(SysRole::getId))
                .stream().map(r -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("roleCode", r.getRoleCode());
                    m.put("roleName", r.getRoleName());
                    m.put("dataScope", r.getDataScope());
                    return m;
                }).toList();
    }

    @Transactional
    public RoleVO create(RoleSaveRequest req) {
        Long tenantId = TenantContext.getTenantId();
        long exists = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, req.getRoleCode()));
        if (exists > 0) {
            throw BizException.conflict("角色编码已存在");
        }
        SysRole role = new SysRole();
        role.setTenantId(tenantId);
        role.setRoleCode(req.getRoleCode().trim().toUpperCase());
        role.setRoleName(req.getRoleName().trim());
        role.setDescription(req.getDescription());
        role.setDataScope(StringUtils.hasText(req.getDataScope()) ? req.getDataScope() : "ALL");
        role.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        roleMapper.insert(role);
        saveMenus(role, req.getMenuIds());
        return toVO(role, req.getMenuIds() == null ? List.of() : req.getMenuIds());
    }

    @Transactional
    public RoleVO update(Long id, RoleSaveRequest req) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw BizException.notFound("角色不存在");
        }
        if ("ADMIN".equals(role.getRoleCode()) && !"ADMIN".equals(req.getRoleCode().trim().toUpperCase())) {
            throw BizException.badRequest("内置管理员角色编码不可修改");
        }
        long exists = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, req.getRoleCode().trim().toUpperCase()).ne(SysRole::getId, id));
        if (exists > 0) {
            throw BizException.conflict("角色编码已存在");
        }
        role.setRoleCode(req.getRoleCode().trim().toUpperCase());
        role.setRoleName(req.getRoleName().trim());
        role.setDescription(req.getDescription());
        if (StringUtils.hasText(req.getDataScope())) {
            role.setDataScope(req.getDataScope());
        }
        if (req.getStatus() != null) {
            role.setStatus(req.getStatus());
        }
        roleMapper.updateById(role);
        if (req.getMenuIds() != null) {
            roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, id));
            saveMenus(role, req.getMenuIds());
        }
        authContextService.evictTenant(role.getTenantId());
        return toVO(role, req.getMenuIds() == null ? List.of() : req.getMenuIds());
    }

    private void saveMenus(SysRole role, List<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return;
        }
        List<SysMenu> menus = menuMapper.selectBatchIds(menuIds);
        Set<Long> valid = new HashSet<>();
        for (SysMenu m : menus) {
            boolean platformMenu = (m.getPerms() != null && m.getPerms().startsWith("platform:")) || m.getId() <= 4;
            if (!platformMenu) {
                valid.add(m.getId());
            }
        }
        for (Long menuId : menuIds) {
            if (valid.contains(menuId)) {
                SysRoleMenu rm = new SysRoleMenu();
                rm.setRoleId(role.getId());
                rm.setMenuId(menuId);
                roleMenuMapper.insert(rm);
            }
        }
    }

    @Transactional
    public void delete(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw BizException.notFound("角色不存在");
        }
        if ("ADMIN".equals(role.getRoleCode())) {
            throw BizException.badRequest("内置管理员角色不能删除");
        }
        Long users = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getRoleId, id));
        if (users != null && users > 0) {
            throw BizException.badRequest("该角色下仍有用户，无法删除");
        }
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, id));
        roleMapper.deleteById(id);
        authContextService.evictTenant(role.getTenantId());
    }

    private RoleVO toVO(SysRole r, List<Long> menuIds) {
        RoleVO vo = new RoleVO();
        vo.setId(r.getId());
        vo.setTenantId(r.getTenantId());
        vo.setRoleCode(r.getRoleCode());
        vo.setRoleName(r.getRoleName());
        vo.setDescription(r.getDescription());
        vo.setDataScope(r.getDataScope());
        vo.setStatus(r.getStatus());
        vo.setCreatedAt(r.getCreatedAt());
        vo.setMenuIds(new ArrayList<>(menuIds));
        return vo;
    }
}
