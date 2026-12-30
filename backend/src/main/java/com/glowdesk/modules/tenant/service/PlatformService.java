package com.glowdesk.modules.tenant.service;

import com.glowdesk.modules.tenant.dto.TenantVO;
import com.glowdesk.modules.tenant.mapper.PlatformMapper;
import com.glowdesk.modules.tenant.mapper.TenTenantMapper;
import com.glowdesk.modules.tenant.entity.TenTenant;
import com.glowdesk.modules.tenant.entity.TenPlan;
import com.glowdesk.modules.tenant.mapper.TenPlanMapper;
import com.glowdesk.common.util.TimeUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PlatformService {

    private final PlatformMapper platformMapper;
    private final TenTenantMapper tenantMapper;
    private final TenPlanMapper planMapper;

    public Map<String, Object> dashboard() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tenantTotal", platformMapper.countTenants());
        result.put("activeTenants", platformMapper.countTenantsByStatus("ACTIVE"));
        result.put("pendingTenants", platformMapper.countTenantsByStatus("PENDING"));
        result.put("disabledTenants", platformMapper.countTenantsByStatus("DISABLED"));
        result.put("storeTotal", platformMapper.countStores());
        result.put("employeeTotal", platformMapper.countEmployees());
        result.put("customerTotal", platformMapper.countCustomers());
        result.put("orderTotal", platformMapper.countOrders());
        result.put("gmv", platformMapper.sumGmv());
        result.put("subscriptionRevenue", platformMapper.sumSubscriptionRevenue());
        result.put("rechargeTotal", platformMapper.sumRecharge());
        result.put("balanceTotal", platformMapper.sumBalance());
        result.put("planDistribution", platformMapper.planDistribution());

        List<Map<String, Object>> trend = new ArrayList<>();
        YearMonth now = YearMonth.now(TimeUtils.ZONE);
        YearMonth from = now.minusMonths(5);
        Map<String, Object> dbTrend = new LinkedHashMap<>();
        for (Map<String, Object> row : platformMapper.tenantTrend(TimeUtils.startOfMonth(from))) {
            dbTrend.put(String.valueOf(row.get("month")), row.get("count"));
        }
        for (int i = 0; i < 6; i++) {
            YearMonth ym = from.plusMonths(i);
            String key = ym.toString();
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("month", key);
            point.put("count", dbTrend.getOrDefault(key, 0));
            trend.add(point);
        }
        result.put("tenantTrend", trend);

        Map<Long, TenPlan> planMap = new LinkedHashMap<>();
        planMapper.selectList(null).forEach(p -> planMap.put(p.getId(), p));
        List<Map<String, Object>> recent = new ArrayList<>();
        List<TenTenant> recentTenants = tenantMapper.selectList(new LambdaQueryWrapper<TenTenant>()
                .orderByDesc(TenTenant::getCreatedAt).last("LIMIT 6"));
        for (TenTenant t : recentTenants) {
            TenPlan p = planMap.get(t.getPlanId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", t.getId());
            row.put("name", t.getName());
            row.put("tenantCode", t.getTenantCode());
            row.put("status", t.getStatus());
            row.put("planName", p == null ? null : p.getPlanName());
            row.put("planExpireAt", t.getPlanExpireAt());
            row.put("createdAt", t.getCreatedAt());
            recent.add(row);
        }
        result.put("recentTenants", recent);
        return result;
    }
}
