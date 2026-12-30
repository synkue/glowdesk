package com.glowdesk.common.task;

import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.config.GlowDeskProperties;
import com.glowdesk.modules.crm.service.CrmService;
import com.glowdesk.modules.member.service.MemberService;
import com.glowdesk.modules.report.service.ReportService;
import com.glowdesk.modules.tenant.entity.TenTenant;
import com.glowdesk.modules.tenant.service.TenantService;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 定时任务：每日生成回访任务、过期会员卡、刷新经营日汇总。
 * 通过 glowdesk.scheduler.enabled 控制是否启用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledJobs {

    private final GlowDeskProperties properties;
    private final TenantService tenantService;
    private final CrmService crmService;
    private final MemberService memberService;
    private final ReportService reportService;

    /**
     * 每日 00:15：为所有启用租户生成回访任务、过期会员卡、刷新昨日经营汇总
     */
    @Scheduled(cron = "0 15 0 * * ?", zone = "Asia/Shanghai")
    public void dailyMaintenance() {
        if (!properties.getScheduler().isEnabled()) {
            return;
        }
        LocalDate yesterday = TimeUtils.today().minusDays(1);
        List<TenTenant> tenants = tenantService.listAllActive();
        for (TenTenant tenant : tenants) {
            try {
                TenantContext.runAsTenant(tenant.getId(), () -> {
                    try {
                        crmService.generateTasks();
                    } catch (Exception ex) {
                        log.warn("[scheduler] 生成回访任务失败 tenant={}: {}", tenant.getId(), ex.getMessage());
                    }
                    try {
                        int expired = memberService.expireCards(tenant.getId());
                        if (expired > 0) {
                            log.info("[scheduler] tenant={} 过期会员卡 {} 张", tenant.getId(), expired);
                        }
                    } catch (Exception ex) {
                        log.warn("[scheduler] 过期会员卡失败 tenant={}: {}", tenant.getId(), ex.getMessage());
                    }
                    try {
                        reportService.refreshAllStores(yesterday);
                    } catch (Exception ex) {
                        log.warn("[scheduler] 刷新日汇总失败 tenant={}: {}", tenant.getId(), ex.getMessage());
                    }
                });
            } catch (Exception ex) {
                log.warn("[scheduler] 租户任务执行失败 tenant={}: {}", tenant.getId(), ex.getMessage());
            }
        }
    }

    /**
     * 每日 23:50：刷新今日经营汇总
     */
    @Scheduled(cron = "0 50 23 * * ?", zone = "Asia/Shanghai")
    public void refreshTodaySummary() {
        if (!properties.getScheduler().isEnabled()) {
            return;
        }
        LocalDate today = TimeUtils.today();
        List<TenTenant> tenants = tenantService.listAllActive();
        for (TenTenant tenant : tenants) {
            try {
                TenantContext.runAsTenant(tenant.getId(), () -> {
                    try {
                        reportService.refreshAllStores(today);
                    } catch (Exception ex) {
                        log.warn("[scheduler] 刷新今日汇总失败 tenant={}: {}", tenant.getId(), ex.getMessage());
                    }
                });
            } catch (Exception ex) {
                log.warn("[scheduler] 租户任务执行失败 tenant={}: {}", tenant.getId(), ex.getMessage());
            }
        }
    }
}
