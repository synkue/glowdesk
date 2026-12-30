package com.glowdesk.tenant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 租户上下文：由后端认证信息（JWT + 数据库）建立，绝不信任前端提交的 tenant_id。
 * 使用 ThreadLocal 保存，请求结束必须在 finally 中 clear()，防止线程复用导致租户串数据。
 */
public final class TenantContext {

    public static final String ROLE_PLATFORM = "ROLE_PLATFORM";

    private static final ThreadLocal<Ctx> HOLDER = new ThreadLocal<>();

    private static final Set<String> IGNORED_TABLES = Set.of(
            "sys_menu", "sys_role_menu", "sys_user_role", "sys_user_post",
            "sys_dict_type", "sys_dict_data", "sys_login_log", "sys_oper_log",
            "ten_plan", "ten_tenant", "ten_subscription", "flyway_schema_history"
    );

    private TenantContext() {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Ctx {
        private Long userId;
        private String username;
        private String userType;
        private Long tenantId;
        private String tenantName;
        private Long employeeId;
        private Long storeId;
        private String dataScope;
        @Builder.Default
        private Set<Long> storeIds = Collections.emptySet();
        @Builder.Default
        private Set<String> permissions = Collections.emptySet();
        @Builder.Default
        private Set<String> features = Collections.emptySet();
        private boolean platformAdmin;
        private String tokenJti;
        private Long tokenExpiresAt;
    }

    public static void set(Ctx ctx) {
        HOLDER.set(ctx);
    }

    public static Ctx get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static boolean isAuthenticated() {
        return HOLDER.get() != null && HOLDER.get().getUserId() != null;
    }

    public static boolean isPlatformAdmin() {
        Ctx ctx = HOLDER.get();
        return ctx != null && ctx.isPlatformAdmin();
    }

    /**
     * 是否处于租户业务数据隔离状态（非平台管理员且已识别租户）
     */
    public static boolean isTenantScoped() {
        Ctx ctx = HOLDER.get();
        return ctx != null && ctx.getTenantId() != null && !ctx.isPlatformAdmin();
    }

    public static boolean isIgnoredTable(String table) {
        if (table == null) {
            return true;
        }
        String normalized = table.replace("\"", "").toLowerCase();
        if (IGNORED_TABLES.contains(normalized)) {
            return true;
        }
        // 兼容表别名场景：schema.table
        int idx = normalized.lastIndexOf('.');
        if (idx >= 0) {
            normalized = normalized.substring(idx + 1);
        }
        return IGNORED_TABLES.contains(normalized);
    }

    public static Long getTenantId() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.getTenantId();
    }

    public static Long getUserId() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.getUserId();
    }

    public static String getUsername() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.getUsername();
    }

    public static Long getEmployeeId() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.getEmployeeId();
    }

    public static Long getStoreId() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.getStoreId();
    }

    public static String getDataScope() {
        Ctx ctx = HOLDER.get();
        return ctx == null ? null : ctx.getDataScope();
    }

    public static Set<Long> getStoreIds() {
        Ctx ctx = HOLDER.get();
        return ctx == null || ctx.getStoreIds() == null ? Collections.emptySet() : ctx.getStoreIds();
    }

    public static Set<String> getPermissions() {
        Ctx ctx = HOLDER.get();
        return ctx == null || ctx.getPermissions() == null ? Collections.emptySet() : ctx.getPermissions();
    }

    public static Set<String> getFeatures() {
        Ctx ctx = HOLDER.get();
        return ctx == null || ctx.getFeatures() == null ? Collections.emptySet() : ctx.getFeatures();
    }

    public static boolean hasFeature(String feature) {
        return isPlatformAdmin() || getFeatures().contains(feature);
    }

    public static boolean hasPermission(String permission) {
        return getPermissions().contains(permission);
    }

    /**
     * 以指定租户身份执行（用于平台管理员查看租户统计、定时任务、演示数据初始化等内部场景）
     */
    public static <T> T runAsTenant(Long tenantId, Supplier<T> supplier) {
        Ctx previous = HOLDER.get();
        HOLDER.set(Ctx.builder()
                .userId(previous == null ? null : previous.getUserId())
                .username(previous == null ? "system" : previous.getUsername())
                .userType("SYSTEM")
                .tenantId(tenantId)
                .dataScope("ALL")
                .platformAdmin(false)
                .build());
        try {
            return supplier.get();
        } finally {
            if (previous == null) {
                HOLDER.remove();
            } else {
                HOLDER.set(previous);
            }
        }
    }

    public static void runAsTenant(Long tenantId, Runnable runnable) {
        runAsTenant(tenantId, () -> {
            runnable.run();
            return null;
        });
    }
}
