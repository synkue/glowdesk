package com.glowdesk.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.auth.service.AuthContextService;
import com.glowdesk.modules.system.dto.UserSaveRequest;
import com.glowdesk.modules.system.dto.UserVO;
import com.glowdesk.modules.system.entity.SysPost;
import com.glowdesk.modules.system.entity.SysRole;
import com.glowdesk.modules.system.entity.SysUser;
import com.glowdesk.modules.system.entity.SysUserPost;
import com.glowdesk.modules.system.entity.SysUserRole;
import com.glowdesk.modules.system.entity.SysUserStore;
import com.glowdesk.modules.system.mapper.SysPostMapper;
import com.glowdesk.modules.system.mapper.SysRoleMapper;
import com.glowdesk.modules.system.mapper.SysUserMapper;
import com.glowdesk.modules.system.mapper.SysUserPostMapper;
import com.glowdesk.modules.system.mapper.SysUserRoleMapper;
import com.glowdesk.modules.system.mapper.SysUserStoreMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SystemUserService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysPostMapper postMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserPostMapper userPostMapper;
    private final SysUserStoreMapper userStoreMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthContextService authContextService;

    public PageResult<UserVO> page(String keyword, Integer status, Long roleId, long page, long size) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUserType, "TENANT")
                .and(StringUtils.hasText(keyword), w -> w.like(SysUser::getUsername, keyword)
                        .or().like(SysUser::getNickname, keyword).or().like(SysUser::getPhone, keyword))
                .eq(status != null, SysUser::getStatus, status);
        if (roleId != null) {
            List<Long> userIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                            .eq(SysUserRole::getRoleId, roleId)).stream()
                    .map(SysUserRole::getUserId).toList();
            if (userIds.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0, page, size, 0);
            }
            wrapper.in(SysUser::getId, userIds);
        }
        wrapper.orderByDesc(SysUser::getCreatedAt);
        Page<SysUser> result = userMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return new PageResult<>(toVOs(result.getRecords()), result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    private List<UserVO> toVOs(List<SysUser> users) {
        if (users.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> ids = users.stream().map(SysUser::getId).toList();
        List<SysUserRole> userRoles = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>().in(SysUserRole::getUserId, ids));
        Map<Long, SysRole> roleMap = roleMapper.selectList(null).stream().collect(Collectors.toMap(SysRole::getId, r -> r));
        Map<Long, List<Long>> roleIdsByUser = new HashMap<>();
        Map<Long, List<String>> roleNamesByUser = new HashMap<>();
        for (SysUserRole ur : userRoles) {
            roleIdsByUser.computeIfAbsent(ur.getUserId(), k -> new ArrayList<>()).add(ur.getRoleId());
            SysRole role = roleMap.get(ur.getRoleId());
            if (role != null) {
                roleNamesByUser.computeIfAbsent(ur.getUserId(), k -> new ArrayList<>()).add(role.getRoleName());
            }
        }
        List<SysUserPost> userPosts = userPostMapper.selectList(new LambdaQueryWrapper<SysUserPost>().in(SysUserPost::getUserId, ids));
        Map<Long, List<Long>> postIdsByUser = new HashMap<>();
        for (SysUserPost up : userPosts) {
            postIdsByUser.computeIfAbsent(up.getUserId(), k -> new ArrayList<>()).add(up.getPostId());
        }
        List<SysUserStore> userStores = userStoreMapper.selectList(new LambdaQueryWrapper<SysUserStore>().in(SysUserStore::getUserId, ids));
        Map<Long, List<Long>> storeIdsByUser = new HashMap<>();
        for (SysUserStore us : userStores) {
            storeIdsByUser.computeIfAbsent(us.getUserId(), k -> new ArrayList<>()).add(us.getStoreId());
        }
        List<UserVO> list = new ArrayList<>();
        for (SysUser u : users) {
            UserVO vo = new UserVO();
            vo.setId(u.getId());
            vo.setTenantId(u.getTenantId());
            vo.setUsername(u.getUsername());
            vo.setNickname(u.getNickname());
            vo.setPhone(u.getPhone());
            vo.setEmail(u.getEmail());
            vo.setAvatar(u.getAvatar());
            vo.setGender(u.getGender());
            vo.setUserType(u.getUserType());
            vo.setEmployeeId(u.getEmployeeId());
            vo.setStatus(u.getStatus());
            vo.setLastLoginAt(u.getLastLoginAt());
            vo.setCreatedAt(u.getCreatedAt());
            vo.setRoleIds(roleIdsByUser.getOrDefault(u.getId(), List.of()));
            vo.setRoleNames(roleNamesByUser.getOrDefault(u.getId(), List.of()));
            vo.setPostIds(postIdsByUser.getOrDefault(u.getId(), List.of()));
            vo.setStoreIds(storeIdsByUser.getOrDefault(u.getId(), List.of()));
            list.add(vo);
        }
        return list;
    }

    public List<Map<String, Object>> options() {
        return userMapper.selectList(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserType, "TENANT")
                        .orderByAsc(SysUser::getId)).stream()
                .map(u -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", u.getId());
                    m.put("username", u.getUsername());
                    m.put("nickname", u.getNickname());
                    return m;
                }).toList();
    }

    @Transactional
    public UserVO create(UserSaveRequest req) {
        if (!StringUtils.hasText(req.getPassword())) {
            throw BizException.badRequest("请输入初始密码");
        }
        if (!StringUtils.hasText(req.getUsername())) {
            throw BizException.badRequest("请输入用户名");
        }
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, req.getUsername()));
        if (exists != null && exists > 0) {
            throw BizException.conflict("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setTenantId(TenantContext.getTenantId());
        user.setUsername(req.getUsername().trim());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setNickname(StringUtils.hasText(req.getNickname()) ? req.getNickname() : req.getUsername());
        user.setPhone(req.getPhone());
        user.setEmail(req.getEmail());
        user.setGender(req.getGender());
        user.setEmployeeId(req.getEmployeeId());
        user.setUserType("TENANT");
        user.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        userMapper.insert(user);
        assignRelations(user.getId(), req);
        return toVOs(List.of(user)).get(0);
    }

    @Transactional
    public UserVO update(Long id, UserSaveRequest req) {
        SysUser existing = userMapper.selectById(id);
        if (existing == null || !"TENANT".equals(existing.getUserType())) {
            throw BizException.notFound("用户不存在");
        }
        if (id.equals(TenantContext.getUserId()) && req.getStatus() != null && req.getStatus() == 0) {
            throw BizException.badRequest("不能禁用当前登录账号");
        }
        SysUser update = new SysUser();
        update.setId(id);
        update.setNickname(req.getNickname());
        update.setPhone(req.getPhone());
        update.setEmail(req.getEmail());
        update.setGender(req.getGender());
        update.setEmployeeId(req.getEmployeeId());
        update.setStatus(req.getStatus());
        if (StringUtils.hasText(req.getPassword())) {
            update.setPassword(passwordEncoder.encode(req.getPassword()));
        }
        userMapper.updateById(update);
        if (req.getRoleIds() != null) {
            userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        }
        if (req.getPostIds() != null) {
            userPostMapper.delete(new LambdaQueryWrapper<SysUserPost>().eq(SysUserPost::getUserId, id));
        }
        if (req.getStoreIds() != null) {
            userStoreMapper.delete(new LambdaQueryWrapper<SysUserStore>().eq(SysUserStore::getUserId, id));
        }
        assignRelations(id, req);
        authContextService.evictUser(existing.getTenantId(), id);
        SysUser fresh = userMapper.selectById(id);
        return toVOs(List.of(fresh)).get(0);
    }

    private void assignRelations(Long userId, UserSaveRequest req) {
        if (req.getRoleIds() != null && !req.getRoleIds().isEmpty()) {
            List<SysRole> roles = roleMapper.selectBatchIds(req.getRoleIds());
            if (roles.isEmpty()) {
                throw BizException.badRequest("所选角色不存在或不属于当前租户");
            }
            for (SysRole role : roles) {
                if (!TenantContext.getTenantId().equals(role.getTenantId())) {
                    throw BizException.forbidden("不能分配其他租户的角色");
                }
                SysUserRole ur = new SysUserRole();
                ur.setUserId(userId);
                ur.setRoleId(role.getId());
                userRoleMapper.insert(ur);
            }
        }
        if (req.getPostIds() != null && !req.getPostIds().isEmpty()) {
            List<SysPost> posts = postMapper.selectBatchIds(req.getPostIds());
            Set<Long> valid = posts.stream().map(SysPost::getId).collect(Collectors.toSet());
            for (Long postId : req.getPostIds()) {
                if (valid.contains(postId)) {
                    SysUserPost up = new SysUserPost();
                    up.setUserId(userId);
                    up.setPostId(postId);
                    userPostMapper.insert(up);
                }
            }
        }
        if (req.getStoreIds() != null && !req.getStoreIds().isEmpty()) {
            for (Long storeId : req.getStoreIds()) {
                SysUserStore us = new SysUserStore();
                us.setTenantId(TenantContext.getTenantId());
                us.setUserId(userId);
                us.setStoreId(storeId);
                userStoreMapper.insert(us);
            }
        }
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        if (newPassword == null || !newPassword.matches("^(?=.*[A-Za-z])(?=.*\\d).{8,32}$")) {
            throw BizException.badRequest("密码需为 8-32 位且同时包含字母和数字");
        }
        SysUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw BizException.notFound("用户不存在");
        }
        SysUser update = new SysUser();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(update);
        authContextService.evictUser(existing.getTenantId(), id);
    }

    @Transactional
    public void delete(Long id) {
        if (id.equals(TenantContext.getUserId())) {
            throw BizException.badRequest("不能删除当前登录账号");
        }
        SysUser existing = userMapper.selectById(id);
        if (existing == null || !"TENANT".equals(existing.getUserType())) {
            throw BizException.notFound("用户不存在");
        }
        userMapper.deleteById(id);
        authContextService.evictUser(existing.getTenantId(), id);
    }
}
