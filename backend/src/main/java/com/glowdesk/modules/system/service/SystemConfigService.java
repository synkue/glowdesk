package com.glowdesk.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.system.dto.ConfigSaveRequest;
import com.glowdesk.modules.system.entity.SysConfig;
import com.glowdesk.modules.system.mapper.SysConfigMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SystemConfigService {

    private final SysConfigMapper configMapper;

    public List<SysConfig> list(String keyword) {
        return configMapper.selectList(new LambdaQueryWrapper<SysConfig>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysConfig::getConfigKey, keyword)
                        .or().like(SysConfig::getConfigName, keyword))
                .orderByAsc(SysConfig::getConfigKey));
    }

    @Transactional
    public SysConfig save(ConfigSaveRequest req) {
        SysConfig existing = configMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
                .eq(SysConfig::getConfigKey, req.getConfigKey()));
        if (existing != null) {
            existing.setConfigValue(req.getConfigValue());
            existing.setConfigName(req.getConfigName());
            existing.setRemark(req.getRemark());
            configMapper.updateById(existing);
            return existing;
        }
        SysConfig config = new SysConfig();
        config.setTenantId(TenantContext.getTenantId());
        config.setConfigKey(req.getConfigKey().trim());
        config.setConfigValue(req.getConfigValue());
        config.setConfigName(req.getConfigName());
        config.setRemark(req.getRemark());
        configMapper.insert(config);
        return config;
    }

    @Transactional
    public void delete(Long id) {
        SysConfig config = configMapper.selectById(id);
        if (config == null) {
            throw BizException.notFound("参数不存在");
        }
        configMapper.deleteById(id);
    }

    public String getValue(String key, String defaultValue) {
        SysConfig config = configMapper.selectOne(new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key));
        return config == null ? defaultValue : config.getConfigValue();
    }

    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(getValue(key, String.valueOf(defaultValue)).trim());
        } catch (Exception ex) {
            return defaultValue;
        }
    }

    public BigDecimal getDecimal(String key, BigDecimal defaultValue) {
        try {
            return new BigDecimal(getValue(key, defaultValue.toPlainString()).trim());
        } catch (Exception ex) {
            return defaultValue;
        }
    }
}
