package com.glowdesk.modules.auth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.glowdesk.modules.auth.dto.AuthContextData;
import com.glowdesk.modules.auth.mapper.AuthMapper;
import com.glowdesk.modules.system.entity.SysRole;
import com.glowdesk.modules.system.entity.SysUser;
import com.glowdesk.modules.system.mapper.SysUserMapper;
import com.glowdesk.modules.tenant.entity.TenTenant;
import com.glowdesk.modules.tenant.mapper.TenTenantMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 认证上下文：从数据库构建用户权限/租户/门店范围，并使用带租户前缀的 Redis Key 缓存。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthContextService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(30);

    private final SysUserMapper userMapper;
    private final TenTenantMapper tenantMapper;
    private final AuthMapper authMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public String cacheKey(Long tenantId, Long userId) {
        return tenantId == null ? "gd:auth:ctx:p:" + userId : "gd:t" + tenantId + ":auth:ctx:" + userId;
    }

    public AuthContextData getByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || Boolean.TRUE.equals(user.getDeleted()) || user.getStatus() == null || user.getStatus() != 1) {
            return null;
        }
        String key = cacheKey(user.getTenantId(), userId);
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                AuthContextData data = objectMapper.readValue(cached, AuthContextData.class);
                if (isTenantUsable(data)) {
                    return data;
                }
                return null;
            }
        } catch (Exception ex) {
            log.warn("读取认证缓存失败，将回退数据库: {}", ex.getMessage());
        }
        AuthContextData data = build(user);
        if (data != null) {
            if (!isTenantUsable(data)) {
                return null;
            }
            cache(data);
        }
        return data;
    }

    public AuthContextData build(SysUser user) {
        if (user == null) {
            return null;
        }
        boolean platform = "PLATFORM".equals(user.getUserType());
        Set<String> permissions = new HashSet<>(authMapper.selectPermissionsByUserId(user.getId()));
        List<SysRole> roles = authMapper.selectRolesByUserId(user.getId());
        String dataScope = resolveScope(roles);
        Set<Long> storeIds = new java.util.LinkedHashSet<>();
        if (!platform && user.getTenantId() != null) {
            storeIds.addAll(authMapper.selectStoreIdsByUserId(user.getId()));
            if (user.getEmployeeId() != null) {
                Long empStore = authMapper.selectEmployeeStoreId(user.getEmployeeId());
                if (empStore != null) {
                    storeIds.add(empStore);
                }
            }
            if ("ALL".equals(dataScope) || storeIds.isEmpty()) {
                storeIds.clear();
                storeIds.addAll(authMapper.selectStoreIdsByTenant(user.getTenantId()));
            }
        }
        if (platform) {
            permissions.add(TenantContext.ROLE_PLATFORM);
        }
        String tenantName = null;
        Set<String> features = new HashSet<>();
        if (!platform && user.getTenantId() != null) {
            TenTenant tenant = tenantMapper.selectById(user.getTenantId());
            if (tenant == null) {
                return null;
            }
            tenantName = tenant.getName();
            if (tenant.getFeatures() != null) {
                features.addAll(tenant.getFeatures());
            }
        }
        return AuthContextData.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .userType(user.getUserType())
                .tenantId(user.getTenantId())
                .tenantName(tenantName)
                .employeeId(user.getEmployeeId())
                .dataScope(dataScope)
                .storeIds(storeIds)
                .permissions(permissions)
                .features(features)
                .build();
    }

    private boolean isTenantUsable(AuthContextData data) {
        if ("PLATFORM".equals(data.getUserType())) {
            return true;
        }
        if (data.getTenantId() == null) {
            return false;
        }
        TenTenant tenant = tenantMapper.selectById(data.getTenantId());
        return tenant != null && "ACTIVE".equals(tenant.getStatus());
    }

    private String resolveScope(List<SysRole> roles) {
        String scope = "OWN";
        boolean any = false;
        for (SysRole role : roles) {
            any = true;
            String s = role.getDataScope();
            if ("ALL".equals(s)) {
                return "ALL";
            }
            if ("STORE".equals(s)) {
                scope = "STORE";
            }
        }
        return any ? scope : "OWN";
    }

    public void cache(AuthContextData data) {
        try {
            String key = cacheKey(data.getTenantId(), data.getUserId());
            redis.opsForValue().set(key, objectMapper.writeValueAsString(data), CACHE_TTL);
        } catch (Exception ex) {
            log.warn("写入认证缓存失败: {}", ex.getMessage());
        }
    }

    public void evictUser(Long tenantId, Long userId) {
        try {
            redis.delete(cacheKey(tenantId, userId));
        } catch (Exception ex) {
            log.warn("清除认证缓存失败: {}", ex.getMessage());
        }
    }

    public void evictTenant(Long tenantId) {
        if (tenantId == null) {
            return;
        }
        String pattern = "gd:t" + tenantId + ":auth:ctx:*";
        try (Cursor<String> cursor = redis.scan(ScanOptions.scanOptions().match(pattern).count(200).build())) {
            while (cursor.hasNext()) {
                redis.delete(cursor.next());
            }
        } catch (Exception ex) {
            log.warn("清除租户认证缓存失败: {}", ex.getMessage());
        }
    }
}
