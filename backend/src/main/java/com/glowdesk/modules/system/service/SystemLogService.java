package com.glowdesk.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.modules.system.entity.SysLoginLog;
import com.glowdesk.modules.system.entity.SysOperLog;
import com.glowdesk.modules.system.mapper.SysLoginLogMapper;
import com.glowdesk.modules.system.mapper.SysOperLogMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SystemLogService {

    private final SysLoginLogMapper loginLogMapper;
    private final SysOperLogMapper operLogMapper;

    public PageResult<SysLoginLog> loginLogs(String keyword, String status, long page, long size) {
        LambdaQueryWrapper<SysLoginLog> wrapper = new LambdaQueryWrapper<SysLoginLog>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysLoginLog::getUsername, keyword)
                        .or().like(SysLoginLog::getIp, keyword))
                .eq(StringUtils.hasText(status), SysLoginLog::getStatus, status)
                .orderByDesc(SysLoginLog::getCreatedAt);
        if (TenantContext.isPlatformAdmin()) {
            wrapper.apply("tenant_id IS NULL");
        } else {
            wrapper.eq(SysLoginLog::getTenantId, TenantContext.getTenantId());
        }
        Page<SysLoginLog> result = loginLogMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return PageResult.of(result);
    }

    public PageResult<SysOperLog> operLogs(String keyword, String status, String module, long page, long size) {
        LambdaQueryWrapper<SysOperLog> wrapper = new LambdaQueryWrapper<SysOperLog>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysOperLog::getUsername, keyword)
                        .or().like(SysOperLog::getOperation, keyword).or().like(SysOperLog::getRequestUri, keyword))
                .eq(StringUtils.hasText(status), SysOperLog::getStatus, status)
                .eq(StringUtils.hasText(module), SysOperLog::getModule, module)
                .orderByDesc(SysOperLog::getCreatedAt);
        if (TenantContext.isPlatformAdmin()) {
            wrapper.apply("tenant_id IS NULL");
        } else {
            wrapper.eq(SysOperLog::getTenantId, TenantContext.getTenantId());
        }
        Page<SysOperLog> result = operLogMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return PageResult.of(result);
    }
}
