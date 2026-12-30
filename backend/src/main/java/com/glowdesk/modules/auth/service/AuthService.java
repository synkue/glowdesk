package com.glowdesk.modules.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.common.util.WebUtils;
import com.glowdesk.config.GlowDeskProperties;
import com.glowdesk.modules.auth.dto.AuthContextData;
import com.glowdesk.modules.auth.dto.ChangePasswordRequest;
import com.glowdesk.modules.auth.dto.LoginRequest;
import com.glowdesk.modules.auth.dto.LoginResponse;
import com.glowdesk.modules.auth.dto.ProfileUpdateRequest;
import com.glowdesk.modules.auth.mapper.AuthMapper;
import com.glowdesk.modules.system.entity.SysLoginLog;
import com.glowdesk.modules.system.entity.SysMenu;
import com.glowdesk.modules.system.entity.SysUser;
import com.glowdesk.modules.system.mapper.SysLoginLogMapper;
import com.glowdesk.modules.system.mapper.SysMenuMapper;
import com.glowdesk.modules.system.mapper.SysUserMapper;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.entity.TenTenant;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import com.glowdesk.modules.tenant.mapper.TenTenantMapper;
import com.glowdesk.security.JwtService;
import com.glowdesk.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String FAIL_PREFIX = "gd:login:fail:";
    private static final String REFRESH_PREFIX = "gd:auth:refresh:";
    private static final String BLACKLIST_PREFIX = "gd:auth:blacklist:";
    private static final int MAX_FAIL = 5;
    private static final Duration LOCK_TTL = Duration.ofMinutes(10);

    private final SysUserMapper userMapper;
    private final SysMenuMapper menuMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final TenTenantMapper tenantMapper;
    private final TenStoreMapper storeMapper;
    private final AuthMapper authMapper;
    private final AuthContextService authContextService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final StringRedisTemplate redis;
    private final GlowDeskProperties properties;

    public LoginResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        String username = request.getUsername().trim();
        String failKey = FAIL_PREFIX + username.toLowerCase();
        String failCount = redis.opsForValue().get(failKey);
        if (failCount != null && Integer.parseInt(failCount) >= MAX_FAIL) {
            throw new BizException(429, HttpStatus.TOO_MANY_REQUESTS, "登录失败次数过多，请 10 分钟后再试");
        }
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            Long count = redis.opsForValue().increment(failKey);
            if (count != null && count == 1) {
                redis.expire(failKey, LOCK_TTL);
            }
            saveLoginLog(user, username, user == null ? null : user.getUserType(),
                    httpRequest, "FAIL", "用户名或密码错误", user == null ? null : user.getTenantId());
            throw new BizException(401, HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            saveLoginLog(user, username, user.getUserType(), httpRequest, "FAIL", "账号已被禁用", user.getTenantId());
            throw new BizException(403, HttpStatus.FORBIDDEN, "账号已被禁用，请联系管理员");
        }
        if (!"PLATFORM".equals(user.getUserType())) {
            TenTenant tenant = user.getTenantId() == null ? null : tenantMapper.selectById(user.getTenantId());
            if (tenant == null) {
                saveLoginLog(user, username, user.getUserType(), httpRequest, "FAIL", "租户不存在", user.getTenantId());
                throw new BizException(403, HttpStatus.FORBIDDEN, "所属租户不存在或已删除");
            }
            if ("PENDING".equals(tenant.getStatus())) {
                saveLoginLog(user, username, user.getUserType(), httpRequest, "FAIL", "租户待审核", user.getTenantId());
                throw new BizException(403, HttpStatus.FORBIDDEN, "租户正在等待平台审核，请稍后再试");
            }
            if ("DISABLED".equals(tenant.getStatus()) || "REJECTED".equals(tenant.getStatus())) {
                saveLoginLog(user, username, user.getUserType(), httpRequest, "FAIL", "租户不可用", user.getTenantId());
                throw new BizException(403, HttpStatus.FORBIDDEN, "租户已被禁用或审核未通过，请联系平台管理员");
            }
            if (tenant.getPlanExpireAt() != null && tenant.getPlanExpireAt().isBefore(TimeUtils.now())) {
                saveLoginLog(user, username, user.getUserType(), httpRequest, "FAIL", "套餐已到期", user.getTenantId());
                throw new BizException(403, HttpStatus.FORBIDDEN, "租户套餐已到期，请联系平台续费");
            }
        }
        AuthContextData data = authContextService.build(user);
        if (data == null) {
            throw new BizException(403, HttpStatus.FORBIDDEN, "账号信息异常，无法登录");
        }
        redis.delete(failKey);
        user.setLastLoginAt(TimeUtils.now());
        userMapper.updateById(user);
        authContextService.cache(data);
        saveLoginLog(user, username, user.getUserType(), httpRequest, "SUCCESS", "登录成功", user.getTenantId());
        return issueTokens(user, data, true);
    }

    public LoginResponse refresh(String refreshToken) {
        String key = REFRESH_PREFIX + refreshToken;
        String userIdStr = redis.opsForValue().get(key);
        if (userIdStr == null) {
            throw new BizException(401, HttpStatus.UNAUTHORIZED, "刷新令牌已失效，请重新登录");
        }
        Long userId = Long.valueOf(userIdStr);
        redis.delete(key);
        SysUser user = userMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(401, HttpStatus.UNAUTHORIZED, "账号不可用，请重新登录");
        }
        if (!"PLATFORM".equals(user.getUserType())) {
            TenTenant tenant = tenantMapper.selectById(user.getTenantId());
            if (tenant == null || !"ACTIVE".equals(tenant.getStatus())) {
                throw new BizException(401, HttpStatus.UNAUTHORIZED, "租户不可用，请重新登录");
            }
        }
        AuthContextData data = authContextService.build(user);
        authContextService.cache(data);
        return issueTokens(user, data, true);
    }

    private LoginResponse issueTokens(SysUser user, AuthContextData data, boolean withMenus) {
        JwtService.TokenPayload access = jwtService.createAccessToken(user.getId(), user.getTenantId(), user.getUserType());
        String refreshToken = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        redis.opsForValue().set(REFRESH_PREFIX + refreshToken, String.valueOf(user.getId()),
                Duration.ofDays(properties.getJwt().getRefreshTokenDays()));
        return buildResponse(user, data, access.token(), refreshToken, jwtService.accessTokenSeconds());
    }

    public LoginResponse me() {
        TenantContext.Ctx ctx = TenantContext.get();
        if (ctx == null) {
            throw new BizException(401, HttpStatus.UNAUTHORIZED, "未登录");
        }
        AuthContextData data = authContextService.getByUserId(ctx.getUserId());
        if (data == null) {
            throw new BizException(401, HttpStatus.UNAUTHORIZED, "登录状态已失效");
        }
        SysUser user = userMapper.selectById(ctx.getUserId());
        return buildResponse(user, data, null, null, 0);
    }

    public void logout(String refreshToken) {
        TenantContext.Ctx ctx = TenantContext.get();
        if (ctx != null && ctx.getTokenJti() != null && ctx.getTokenExpiresAt() != null) {
            long ttl = ctx.getTokenExpiresAt() - System.currentTimeMillis() / 1000;
            if (ttl > 0) {
                redis.opsForValue().set(BLACKLIST_PREFIX + ctx.getTokenJti(), "1", Duration.ofSeconds(ttl));
            }
        }
        if (refreshToken != null && !refreshToken.isBlank()) {
            redis.delete(REFRESH_PREFIX + refreshToken);
        }
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        SysUser user = userMapper.selectById(TenantContext.getUserId());
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw BizException.badRequest("原密码不正确");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw BizException.badRequest("新密码不能与原密码相同");
        }
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userMapper.updateById(update);
        authContextService.evictUser(user.getTenantId(), user.getId());
    }

    @Transactional
    public LoginResponse updateProfile(ProfileUpdateRequest request) {
        Long userId = TenantContext.getUserId();
        SysUser update = new SysUser();
        update.setId(userId);
        update.setNickname(request.getNickname());
        update.setPhone(request.getPhone());
        update.setEmail(request.getEmail());
        update.setGender(request.getGender());
        update.setAvatar(request.getAvatar());
        userMapper.updateById(update);
        authContextService.evictUser(TenantContext.getTenantId(), userId);
        return me();
    }

    private LoginResponse buildResponse(SysUser user, AuthContextData data, String accessToken, String refreshToken, long expiresIn) {
        LoginResponse.UserInfo info = LoginResponse.UserInfo.builder()
                .id(user.getId()).username(user.getUsername()).nickname(user.getNickname())
                .userType(user.getUserType()).tenantId(user.getTenantId()).tenantName(data.getTenantName())
                .employeeId(user.getEmployeeId()).avatar(user.getAvatar()).phone(user.getPhone())
                .email(user.getEmail()).gender(user.getGender()).build();

        List<LoginResponse.MenuNode> menus = buildMenus(authMapper.selectMenuIdsByUserId(user.getId()));

        List<LoginResponse.StoreOption> stores = new ArrayList<>();
        Long defaultStoreId = null;
        if (!"PLATFORM".equals(data.getUserType()) && data.getTenantId() != null) {
            List<TenStore> storeList = storeMapper.selectList(new LambdaQueryWrapper<TenStore>()
                    .eq(TenStore::getTenantId, data.getTenantId())
                    .eq(TenStore::getStatus, 1)
                    .orderByAsc(TenStore::getId));
            for (TenStore s : storeList) {
                if ("ALL".equals(data.getDataScope()) || data.getStoreIds().isEmpty() || data.getStoreIds().contains(s.getId())) {
                    stores.add(new LoginResponse.StoreOption(s.getId(), s.getName(), s.getIsHeadquarter(), s.getBusinessStatus()));
                }
            }
            if (!"ALL".equals(data.getDataScope())) {
                if (!stores.isEmpty()) {
                    defaultStoreId = stores.get(0).getId();
                }
            }
        }
        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(expiresIn)
                .user(info)
                .permissions(new ArrayList<>(data.getPermissions()))
                .features(new ArrayList<>(data.getFeatures()))
                .menus(menus)
                .stores(stores)
                .defaultStoreId(defaultStoreId)
                .dataScope(data.getDataScope())
                .build();
    }

    private List<LoginResponse.MenuNode> buildMenus(List<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return new ArrayList<>();
        }
        List<SysMenu> menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .in(SysMenu::getId, menuIds)
                .eq(SysMenu::getStatus, 1)
                .in(SysMenu::getMenuType, List.of("DIR", "MENU"))
                .orderByAsc(SysMenu::getSortOrder)
                .orderByAsc(SysMenu::getId));
        Map<Long, LoginResponse.MenuNode> map = new LinkedHashMap<>();
        menus.stream().sorted(Comparator.comparing(SysMenu::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(SysMenu::getId))
                .forEach(m -> map.put(m.getId(), LoginResponse.MenuNode.builder()
                        .id(m.getId()).parentId(m.getParentId()).name(m.getMenuName())
                        .path(m.getPath()).component(m.getComponent()).icon(m.getIcon())
                        .type(m.getMenuType()).sortOrder(m.getSortOrder()).children(new ArrayList<>()).build()));
        List<LoginResponse.MenuNode> roots = new ArrayList<>();
        for (LoginResponse.MenuNode node : map.values()) {
            if (node.getParentId() != null && node.getParentId() != 0 && map.containsKey(node.getParentId())) {
                map.get(node.getParentId()).getChildren().add(node);
            } else {
                roots.add(node);
            }
        }
        roots.removeIf(node -> "DIR".equals(node.getType()) && (node.getChildren() == null || node.getChildren().isEmpty()));
        return roots;
    }

    private void saveLoginLog(SysUser user, String username, String userType, HttpServletRequest request,
                              String status, String message, Long tenantId) {
        try {
            SysLoginLog logEntity = new SysLoginLog();
            logEntity.setTenantId(user != null ? user.getTenantId() : tenantId);
            logEntity.setUserId(user == null ? null : user.getId());
            logEntity.setUsername(username);
            logEntity.setUserType(userType);
            logEntity.setIp(WebUtils.clientIp(request));
            logEntity.setUserAgent(WebUtils.userAgent(request));
            logEntity.setStatus(status);
            logEntity.setMessage(message);
            logEntity.setCreatedAt(OffsetDateTime.now());
            loginLogMapper.insert(logEntity);
        } catch (Exception ex) {
            log.warn("记录登录日志失败: {}", ex.getMessage());
        }
    }
}
