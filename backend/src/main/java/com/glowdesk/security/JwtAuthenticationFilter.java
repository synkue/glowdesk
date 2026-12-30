package com.glowdesk.security;

import com.glowdesk.modules.auth.dto.AuthContextData;
import com.glowdesk.modules.auth.service.AuthContextService;
import com.glowdesk.tenant.TenantContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器：解析 Token -> 建立租户上下文与权限上下文 -> 请求结束清理 ThreadLocal。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BLACKLIST_PREFIX = "gd:auth:blacklist:";

    private final JwtService jwtService;
    private final AuthContextService authContextService;
    private final StringRedisTemplate redis;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String header = request.getHeader("Authorization");
            if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
                String token = header.substring(7);
                authenticate(request, token);
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticate(HttpServletRequest request, String token) {
        Claims claims;
        try {
            claims = jwtService.parse(token);
        } catch (JwtException | IllegalArgumentException ex) {
            return;
        }
        if (!"ACCESS".equals(claims.get("type", String.class))) {
            return;
        }
        String jti = claims.getId();
        if (jti != null && Boolean.TRUE.equals(redis.hasKey(BLACKLIST_PREFIX + jti))) {
            return;
        }
        Long userId;
        try {
            userId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException ex) {
            return;
        }
        AuthContextData data = authContextService.getByUserId(userId);
        if (data == null) {
            return;
        }
        // 租户身份只取自已签名的 JWT 与数据库，忽略任何前端传入的 tenantId
        if (data.getTenantId() != null && claims.get("tenantId") != null
                && !data.getTenantId().equals(((Number) claims.get("tenantId")).longValue())) {
            return;
        }
        boolean platform = "PLATFORM".equals(data.getUserType());
        Long storeId = resolveStoreId(request, data);
        TenantContext.Ctx ctx = TenantContext.Ctx.builder()
                .userId(data.getUserId())
                .username(data.getUsername())
                .userType(data.getUserType())
                .tenantId(data.getTenantId())
                .tenantName(data.getTenantName())
                .employeeId(data.getEmployeeId())
                .storeId(storeId)
                .dataScope(data.getDataScope())
                .storeIds(data.getStoreIds() == null ? java.util.Collections.emptySet() : data.getStoreIds())
                .permissions(data.getPermissions() == null ? java.util.Collections.emptySet() : data.getPermissions())
                .features(data.getFeatures() == null ? java.util.Collections.emptySet() : data.getFeatures())
                .platformAdmin(platform)
                .tokenJti(jti)
                .tokenExpiresAt(claims.getExpiration() == null ? null : claims.getExpiration().getTime() / 1000)
                .build();
        TenantContext.set(ctx);
        List<SimpleGrantedAuthority> authorities = ctx.getPermissions().stream()
                .map(SimpleGrantedAuthority::new).toList();
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(data.getUserId(), null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private Long resolveStoreId(HttpServletRequest request, AuthContextData data) {
        String header = request.getHeader("X-Store-Id");
        Long requested = null;
        if (StringUtils.hasText(header)) {
            try {
                requested = Long.valueOf(header.trim());
            } catch (NumberFormatException ignored) {
                // 非法门店参数直接忽略
            }
        }
        if ("ALL".equals(data.getDataScope())) {
            if (requested != null) {
                return requested;
            }
            if (data.getStoreIds() != null && !data.getStoreIds().isEmpty()) {
                return data.getStoreIds().iterator().next();
            }
            return null;
        }
        if (requested != null && data.getStoreIds() != null && data.getStoreIds().contains(requested)) {
            return requested;
        }
        if (data.getStoreIds() != null && !data.getStoreIds().isEmpty()) {
            return data.getStoreIds().iterator().next();
        }
        return null;
    }
}
