package com.glowdesk.modules.tenant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.NoGenerator;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.ai.entity.AiConfig;
import com.glowdesk.modules.ai.mapper.AiConfigMapper;
import com.glowdesk.modules.auth.service.AuthContextService;
import com.glowdesk.modules.employee.mapper.EmpEmployeeMapper;
import com.glowdesk.modules.member.entity.MemLevel;
import com.glowdesk.modules.member.mapper.MemLevelMapper;
import com.glowdesk.modules.system.entity.SysConfig;
import com.glowdesk.modules.system.entity.SysMenu;
import com.glowdesk.modules.system.entity.SysRole;
import com.glowdesk.modules.system.entity.SysRoleMenu;
import com.glowdesk.modules.system.entity.SysUser;
import com.glowdesk.modules.system.entity.SysUserRole;
import com.glowdesk.modules.system.mapper.SysConfigMapper;
import com.glowdesk.modules.system.mapper.SysMenuMapper;
import com.glowdesk.modules.system.mapper.SysRoleMapper;
import com.glowdesk.modules.system.mapper.SysRoleMenuMapper;
import com.glowdesk.modules.system.mapper.SysUserMapper;
import com.glowdesk.modules.system.mapper.SysUserRoleMapper;
import com.glowdesk.modules.tenant.dto.TenantApproveRequest;
import com.glowdesk.modules.tenant.dto.TenantCreateRequest;
import com.glowdesk.modules.tenant.dto.TenantRegisterRequest;
import com.glowdesk.modules.tenant.dto.TenantRenewRequest;
import com.glowdesk.modules.tenant.dto.TenantVO;
import com.glowdesk.modules.tenant.entity.TenPlan;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.entity.TenSubscription;
import com.glowdesk.modules.tenant.entity.TenTenant;
import com.glowdesk.modules.tenant.mapper.TenPlanMapper;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import com.glowdesk.modules.tenant.mapper.TenSubscriptionMapper;
import com.glowdesk.modules.tenant.mapper.TenTenantMapper;
import com.glowdesk.modules.tenant.mapper.TenantStatsMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenTenantMapper tenantMapper;
    private final TenPlanMapper planMapper;
    private final TenSubscriptionMapper subscriptionMapper;
    private final TenStoreMapper storeMapper;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;
    private final SysConfigMapper configMapper;
    private final MemLevelMapper levelMapper;
    private final AiConfigMapper aiConfigMapper;
    private final EmpEmployeeMapper employeeMapper;
    private final TenantStatsMapper statsMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthContextService authContextService;

    private record RoleDef(String code, String name, String description, String scope, List<String> perms) {
    }

    private static final Map<String, RoleDef> ROLE_DEFS = new LinkedHashMap<>();

    static {
        ROLE_DEFS.put("ADMIN", new RoleDef("ADMIN", "管理员", "拥有租户全部功能权限", "ALL", null));
        ROLE_DEFS.put("MANAGER", new RoleDef("MANAGER", "门店经理", "管理本门店客户、预约、收银与经营数据", "STORE", List.of(
                "dashboard:view", "crm:customer:list", "crm:customer:add", "crm:customer:edit", "crm:customer:view",
                "crm:followup:list", "crm:followup:add", "crm:followup:edit",
                "appointment:list", "appointment:add", "appointment:edit", "appointment:status",
                "schedule:list", "schedule:edit", "schedule:leave",
                "store:list", "service:list", "employee:list", "member:list", "member:recharge", "member:edit",
                "marketing:list", "marketing:issue", "order:cashier", "order:list", "order:discount",
                "refund:list", "refund:apply", "commission:view", "finance:view",
                "inventory:list", "inventory:edit", "inventory:purchase", "inventory:adjust",
                "ai:view", "ai:analyze")));
        ROLE_DEFS.put("STAFF", new RoleDef("STAFF", "美容师/技师", "查看与处理自己的客户、预约与服务", "OWN", List.of(
                "dashboard:view", "crm:customer:list", "crm:customer:add", "crm:customer:edit", "crm:customer:view",
                "crm:followup:list", "crm:followup:add", "appointment:list", "appointment:add", "appointment:edit",
                "appointment:status", "schedule:list", "service:list", "employee:list", "member:list",
                "order:list", "order:cashier", "ai:view", "ai:analyze")));
        ROLE_DEFS.put("CASHIER", new RoleDef("CASHIER", "收银员", "负责收银开单、会员充值与退款申请", "STORE", List.of(
                "dashboard:view", "crm:customer:list", "crm:customer:add", "crm:customer:view",
                "appointment:list", "service:list", "member:list", "member:recharge",
                "marketing:list", "marketing:issue", "order:cashier", "order:list",
                "refund:list", "refund:apply", "inventory:list")));
        ROLE_DEFS.put("FINANCE", new RoleDef("FINANCE", "财务", "负责退款审核、提成结算与财务报表", "ALL", List.of(
                "dashboard:view", "order:list", "refund:list", "refund:audit", "commission:view", "commission:settle",
                "commission:approve", "finance:view", "finance:settle", "finance:export", "inventory:list")));
    }

    @Transactional
    public TenantVO createTenant(TenantCreateRequest req) {
        TenPlan plan = requirePlan(req.getPlanId());
        String code = req.getTenantCode() == null || req.getTenantCode().isBlank()
                ? generateTenantCode() : req.getTenantCode().trim().toUpperCase();
        if (tenantMapper.selectCount(new LambdaQueryWrapper<TenTenant>().eq(TenTenant::getTenantCode, code)) > 0) {
            throw BizException.conflict("租户编码已存在");
        }
        ensureUsernameAvailable(req.getAdminUsername());
        int months = req.getMonths() == null ? 12 : req.getMonths();
        OffsetDateTime start = TimeUtils.now();
        OffsetDateTime end = start.plusMonths(months);
        BigDecimal amount = plan.getPriceMonthly().multiply(BigDecimal.valueOf(months));

        TenTenant tenant = new TenTenant();
        tenant.setTenantCode(code);
        tenant.setName(req.getName().trim());
        tenant.setIndustry(req.getIndustry());
        tenant.setContactName(req.getContactName());
        tenant.setContactPhone(req.getContactPhone());
        tenant.setPlanId(plan.getId());
        tenant.setPlanExpireAt(end);
        tenant.setStatus("ACTIVE");
        tenant.setMaxStores(plan.getMaxStores());
        tenant.setMaxEmployees(plan.getMaxEmployees());
        tenant.setFeatures(new ArrayList<>(plan.getFeatures() == null ? List.of() : plan.getFeatures()));
        tenantMapper.insert(tenant);

        recordSubscription(tenant.getId(), plan, "NEW", months, amount, start, end, "平台开通租户");
        provisionDefaults(tenant, req.getAdminUsername(), req.getAdminPassword(),
                req.getAdminNickname() == null ? req.getName() + "管理员" : req.getAdminNickname());
        return toVO(tenant, plan, false);
    }

    @Transactional
    public TenTenant registerTenant(TenantRegisterRequest req) {
        TenPlan plan = planMapper.selectOne(new LambdaQueryWrapper<TenPlan>().eq(TenPlan::getPlanCode, "TRIAL"));
        if (plan == null) {
            throw BizException.badRequest("免费体验套餐未配置，请联系平台管理员");
        }
        ensureUsernameAvailable(req.getAdminUsername());
        int days = plan.getTrialDays() == null || plan.getTrialDays() <= 0 ? 14 : plan.getTrialDays();
        OffsetDateTime start = TimeUtils.now();
        OffsetDateTime end = start.plusDays(days);

        TenTenant tenant = new TenTenant();
        tenant.setTenantCode(generateTenantCode());
        tenant.setName(req.getTenantName().trim());
        tenant.setIndustry(req.getIndustry());
        tenant.setContactName(req.getContactName());
        tenant.setContactPhone(req.getContactPhone());
        tenant.setPlanId(plan.getId());
        tenant.setPlanExpireAt(end);
        tenant.setStatus("PENDING");
        tenant.setMaxStores(plan.getMaxStores());
        tenant.setMaxEmployees(plan.getMaxEmployees());
        tenant.setFeatures(new ArrayList<>(plan.getFeatures() == null ? List.of() : plan.getFeatures()));
        tenantMapper.insert(tenant);

        recordSubscription(tenant.getId(), plan, "REGISTER", 0, BigDecimal.ZERO, start, end, "自助注册体验");
        provisionDefaults(tenant, req.getAdminUsername(), req.getAdminPassword(), req.getContactName() + "管理员");
        return tenant;
    }

    @Transactional
    public TenantVO approve(Long id, TenantApproveRequest req) {
        TenTenant tenant = requireTenant(id);
        if (!"PENDING".equals(tenant.getStatus())) {
            throw BizException.badRequest("仅待审核状态的租户可以审核");
        }
        if (Boolean.TRUE.equals(req.getApproved())) {
            tenant.setStatus("ACTIVE");
            tenant.setRejectReason(null);
            TenPlan plan = tenant.getPlanId() == null ? null : planMapper.selectById(tenant.getPlanId());
            if (plan != null && plan.getTrialDays() != null && plan.getTrialDays() > 0) {
                tenant.setPlanExpireAt(TimeUtils.now().plusDays(plan.getTrialDays()));
            }
        } else {
            tenant.setStatus("REJECTED");
            tenant.setRejectReason(req.getReason() == null ? "审核未通过" : req.getReason());
        }
        tenantMapper.updateById(tenant);
        authContextService.evictTenant(id);
        return toVO(tenant, tenant.getPlanId() == null ? null : planMapper.selectById(tenant.getPlanId()), false);
    }

    @Transactional
    public void updateStatus(Long id, String status, String reason) {
        if (!List.of("ACTIVE", "DISABLED").contains(status)) {
            throw BizException.badRequest("不支持的租户状态");
        }
        TenTenant tenant = requireTenant(id);
        tenant.setStatus(status);
        if ("DISABLED".equals(status) && reason != null) {
            tenant.setRejectReason(reason);
        }
        tenantMapper.updateById(tenant);
        authContextService.evictTenant(id);
    }

    @Transactional
    public TenantVO renew(Long id, TenantRenewRequest req) {
        TenTenant tenant = requireTenant(id);
        TenPlan plan = requirePlan(req.getPlanId());
        OffsetDateTime now = TimeUtils.now();
        OffsetDateTime base = tenant.getPlanExpireAt() != null && tenant.getPlanExpireAt().isAfter(now)
                ? tenant.getPlanExpireAt() : now;
        OffsetDateTime end = base.plusMonths(req.getMonths());
        String action = plan.getId().equals(tenant.getPlanId()) ? "RENEW" : "UPGRADE";
        BigDecimal amount = req.getAmount() == null
                ? plan.getPriceMonthly().multiply(BigDecimal.valueOf(req.getMonths())) : req.getAmount();

        tenant.setPlanId(plan.getId());
        tenant.setMaxStores(plan.getMaxStores());
        tenant.setMaxEmployees(plan.getMaxEmployees());
        tenant.setFeatures(new ArrayList<>(plan.getFeatures() == null ? List.of() : plan.getFeatures()));
        tenant.setPlanExpireAt(end);
        if ("PENDING".equals(tenant.getStatus())) {
            tenant.setStatus("ACTIVE");
        }
        tenantMapper.updateById(tenant);
        recordSubscription(id, plan, action, req.getMonths(), amount, now, end, req.getRemark());
        authContextService.evictTenant(id);
        return toVO(tenant, plan, false);
    }

    @Transactional
    public void updateTenantInfo(Long id, TenantCreateRequest req) {
        TenTenant tenant = requireTenant(id);
        if (req.getName() != null && !req.getName().isBlank()) {
            tenant.setName(req.getName().trim());
        }
        tenant.setIndustry(req.getIndustry());
        tenant.setContactName(req.getContactName());
        tenant.setContactPhone(req.getContactPhone());
        tenantMapper.updateById(tenant);
        authContextService.evictTenant(id);
    }

    public PageResult<TenantVO> page(String keyword, String status, Long planId, long page, long size) {
        LambdaQueryWrapper<TenTenant> wrapper = new LambdaQueryWrapper<TenTenant>()
                .and(keyword != null && !keyword.isBlank(), w -> w.like(TenTenant::getName, keyword)
                        .or().like(TenTenant::getTenantCode, keyword)
                        .or().like(TenTenant::getContactName, keyword)
                        .or().like(TenTenant::getContactPhone, keyword))
                .eq(status != null && !status.isBlank(), TenTenant::getStatus, status)
                .eq(planId != null, TenTenant::getPlanId, planId)
                .orderByDesc(TenTenant::getCreatedAt);
        Page<TenTenant> result = tenantMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        Map<Long, TenPlan> planMap = new LinkedHashMap<>();
        planMapper.selectList(null).forEach(p -> planMap.put(p.getId(), p));
        List<TenantVO> records = result.getRecords().stream()
                .map(t -> toVO(t, planMap.get(t.getPlanId()), false)).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    public TenantVO detail(Long id) {
        TenTenant tenant = requireTenant(id);
        TenPlan plan = tenant.getPlanId() == null ? null : planMapper.selectById(tenant.getPlanId());
        return toVO(tenant, plan, true);
    }

    public List<TenSubscription> subscriptions(Long tenantId) {
        return subscriptionMapper.selectList(new LambdaQueryWrapper<TenSubscription>()
                .eq(TenSubscription::getTenantId, tenantId).orderByDesc(TenSubscription::getCreatedAt));
    }

    public List<TenTenant> listAllActive() {
        return tenantMapper.selectList(new LambdaQueryWrapper<TenTenant>().eq(TenTenant::getStatus, "ACTIVE"));
    }

    private void provisionDefaults(TenTenant tenant, String adminUsername, String rawPassword, String adminNickname) {
        Long tenantId = tenant.getId();

        TenStore hq = new TenStore();
        hq.setTenantId(tenantId);
        hq.setStoreCode("S001");
        hq.setName(tenant.getName() + "总店");
        hq.setIsHeadquarter(true);
        hq.setPhone(tenant.getContactPhone());
        hq.setBusinessStatus("OPEN");
        hq.setOpenTime(LocalTime.of(9, 0));
        hq.setCloseTime(LocalTime.of(21, 0));
        hq.setStatus(1);
        storeMapper.insert(hq);

        List<SysMenu> allMenus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>().eq(SysMenu::getStatus, 1));
        Map<Long, SysMenu> menuById = new LinkedHashMap<>();
        List<SysMenu> tenantMenus = new ArrayList<>();
        for (SysMenu m : allMenus) {
            boolean platformMenu = (m.getPerms() != null && m.getPerms().startsWith("platform:")) || m.getId() <= 4;
            if (!platformMenu) {
                tenantMenus.add(m);
                menuById.put(m.getId(), m);
            }
        }
        for (RoleDef def : ROLE_DEFS.values()) {
            SysRole role = new SysRole();
            role.setTenantId(tenantId);
            role.setRoleCode(def.code());
            role.setRoleName(def.name());
            role.setDescription(def.description());
            role.setDataScope(def.scope());
            role.setStatus(1);
            roleMapper.insert(role);

            Set<Long> menuIds = new HashSet<>();
            for (SysMenu menu : tenantMenus) {
                boolean grant = def.perms() == null
                        || (menu.getPerms() != null && def.perms().contains(menu.getPerms()));
                if (grant) {
                    menuIds.add(menu.getId());
                    SysMenu parent = menu.getParentId() == null ? null : menuById.get(menu.getParentId());
                    while (parent != null) {
                        menuIds.add(parent.getId());
                        parent = parent.getParentId() == null ? null : menuById.get(parent.getParentId());
                    }
                }
            }
            for (Long menuId : menuIds) {
                SysRoleMenu rm = new SysRoleMenu();
                rm.setRoleId(role.getId());
                rm.setMenuId(menuId);
                roleMenuMapper.insert(rm);
            }
            if ("ADMIN".equals(def.code())) {
                SysUser admin = new SysUser();
                admin.setTenantId(tenantId);
                admin.setUsername(adminUsername);
                admin.setPassword(passwordEncoder.encode(rawPassword));
                admin.setNickname(adminNickname);
                admin.setPhone(tenant.getContactPhone());
                admin.setUserType("TENANT");
                admin.setStatus(1);
                userMapper.insert(admin);
                SysUserRole ur = new SysUserRole();
                ur.setUserId(admin.getId());
                ur.setRoleId(role.getId());
                userRoleMapper.insert(ur);
            }
        }

        insertLevel(tenantId, "普通会员", 1, new BigDecimal("100.00"), new BigDecimal("1.00"), BigDecimal.ZERO, "#9aa4b2", "消费积分，会员日活动");
        insertLevel(tenantId, "银卡会员", 2, new BigDecimal("95.00"), new BigDecimal("1.20"), new BigDecimal("2000.00"), "#7c8cff", "9.5 折消费，积分 1.2 倍");
        insertLevel(tenantId, "金卡会员", 3, new BigDecimal("90.00"), new BigDecimal("1.50"), new BigDecimal("8000.00"), "#e0a63a", "9 折消费，积分 1.5 倍，生日礼遇");
        insertLevel(tenantId, "钻石会员", 4, new BigDecimal("85.00"), new BigDecimal("2.00"), new BigDecimal("20000.00"), "#7c6cf0", "8.5 折消费，积分 2 倍，专属顾问");

        insertConfig(tenantId, "points.deduct_per_yuan", "100", "积分抵扣比例", "100 积分抵扣 1 元");
        insertConfig(tenantId, "customer.sleep_days", "60", "沉睡客户天数", "超过该天数未消费视为沉睡客户");
        insertConfig(tenantId, "store.currency", "CNY", "结算币种", "默认人民币");

        AiConfig ai = new AiConfig();
        ai.setTenantId(tenantId);
        ai.setProvider("OPENAI_COMPATIBLE");
        ai.setBaseUrl(System.getenv().getOrDefault("GLOWDESK_AI_BASE_URL", "https://api.deepseek.com/v1"));
        ai.setModel(System.getenv().getOrDefault("GLOWDESK_AI_MODEL", "deepseek-chat"));
        ai.setApiKeyEnv("GLOWDESK_AI_API_KEY");
        ai.setTimeoutMs(30000);
        ai.setInputPricePer1k(new BigDecimal("0.002"));
        ai.setOutputPricePer1k(new BigDecimal("0.008"));
        ai.setEnabled(false);
        aiConfigMapper.insert(ai);
    }

    private void insertLevel(Long tenantId, String name, int rank, BigDecimal discount, BigDecimal pointsRate,
                             BigDecimal threshold, String color, String benefits) {
        MemLevel level = new MemLevel();
        level.setTenantId(tenantId);
        level.setLevelName(name);
        level.setRank(rank);
        level.setDiscount(discount);
        level.setPointsRate(pointsRate);
        level.setUpgradeThreshold(threshold);
        level.setColor(color);
        level.setBenefits(benefits);
        level.setStatus(1);
        levelMapper.insert(level);
    }

    private void insertConfig(Long tenantId, String key, String value, String name, String remark) {
        SysConfig config = new SysConfig();
        config.setTenantId(tenantId);
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setConfigName(name);
        config.setRemark(remark);
        configMapper.insert(config);
    }

    private void recordSubscription(Long tenantId, TenPlan plan, String action, int months, BigDecimal amount,
                                    OffsetDateTime start, OffsetDateTime end, String remark) {
        TenSubscription sub = new TenSubscription();
        sub.setTenantId(tenantId);
        sub.setPlanId(plan.getId());
        sub.setAction(action);
        sub.setMonths(months);
        sub.setAmount(amount == null ? BigDecimal.ZERO : amount.setScale(2, RoundingMode.HALF_UP));
        sub.setStartAt(start);
        sub.setEndAt(end);
        sub.setOperatorId(TenantContext.getUserId());
        sub.setRemark(remark);
        subscriptionMapper.insert(sub);
    }

    private void ensureUsernameAvailable(String username) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
        if (count != null && count > 0) {
            throw BizException.conflict("管理员账号已存在，请更换用户名");
        }
    }

    private TenPlan requirePlan(Long planId) {
        TenPlan plan = planMapper.selectById(planId);
        if (plan == null || plan.getStatus() == null || plan.getStatus() != 1) {
            throw BizException.badRequest("套餐不存在或已停用");
        }
        return plan;
    }

    private TenTenant requireTenant(Long id) {
        TenTenant tenant = tenantMapper.selectById(id);
        if (tenant == null) {
            throw BizException.notFound("租户不存在");
        }
        return tenant;
    }

    private String generateTenantCode() {
        for (int i = 0; i < 10; i++) {
            String code = "T" + NoGenerator.code(6);
            if (tenantMapper.selectCount(new LambdaQueryWrapper<TenTenant>().eq(TenTenant::getTenantCode, code)) == 0) {
                return code;
            }
        }
        throw BizException.conflict("生成租户编码失败，请重试");
    }

    private TenantVO toVO(TenTenant t, TenPlan plan, boolean withStats) {
        TenantVO vo = new TenantVO();
        vo.setId(t.getId());
        vo.setTenantCode(t.getTenantCode());
        vo.setName(t.getName());
        vo.setIndustry(t.getIndustry());
        vo.setContactName(t.getContactName());
        vo.setContactPhone(t.getContactPhone());
        vo.setPlanId(t.getPlanId());
        vo.setPlanName(plan == null ? null : plan.getPlanName());
        vo.setPlanExpireAt(t.getPlanExpireAt());
        vo.setStatus(t.getStatus());
        vo.setMaxStores(t.getMaxStores());
        vo.setMaxEmployees(t.getMaxEmployees());
        vo.setFeatures(t.getFeatures());
        vo.setRejectReason(t.getRejectReason());
        vo.setCreatedAt(t.getCreatedAt());
        vo.setStoreCount(statsMapper.countStores(t.getId()));
        vo.setEmployeeCount(statsMapper.countEmployees(t.getId()));
        vo.setUserCount(statsMapper.countUsers(t.getId()));
        if (withStats) {
            vo.setCustomerCount(statsMapper.countCustomers(t.getId()));
            vo.setOrderCount(statsMapper.countOrders(t.getId()));
            vo.setRevenue(statsMapper.sumRevenue(t.getId()));
            vo.setRechargeAmount(statsMapper.sumRecharge(t.getId()));
            vo.setBalanceAmount(statsMapper.sumBalance(t.getId()));
        }
        return vo;
    }

    /**
     * 门店/员工数量限制校验（创建门店、员工前调用）
     */
    public void assertStoreQuota(Long tenantId) {
        TenTenant tenant = requireTenant(tenantId);
        long count = storeMapper.selectCount(new LambdaQueryWrapper<TenStore>()
                .eq(TenStore::getTenantId, tenantId));
        int limit = tenant.getMaxStores() == null ? 1 : tenant.getMaxStores();
        if (count >= limit) {
            throw BizException.forbidden("当前套餐最多支持 " + limit + " 家门店，请升级套餐");
        }
    }

    public void assertEmployeeQuota(Long tenantId) {
        TenTenant tenant = requireTenant(tenantId);
        long count = employeeMapper.selectCount(new LambdaQueryWrapper<com.glowdesk.modules.employee.entity.EmpEmployee>()
                .eq(com.glowdesk.modules.employee.entity.EmpEmployee::getTenantId, tenantId));
        int limit = tenant.getMaxEmployees() == null ? 5 : tenant.getMaxEmployees();
        if (count >= limit) {
            throw BizException.forbidden("当前套餐最多支持 " + limit + " 名员工，请升级套餐");
        }
    }
}
