package com.glowdesk.tenant;

import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.springframework.stereotype.Component;

/**
 * MyBatis-Plus 多租户行级隔离处理器：
 * 所有业务 SQL 自动追加 tenant_id = 当前登录租户，且新增时自动写入 tenant_id。
 * 平台管理员 / 未登录场景（登录查询、定时任务内部逻辑）不启用自动拼接，由业务代码显式控制。
 */
@Component
public class TenantLineHandlerImpl implements TenantLineHandler {

    @Override
    public Expression getTenantId() {
        Long tenantId = TenantContext.getTenantId();
        return new LongValue(tenantId == null ? -1L : tenantId);
    }

    @Override
    public String getTenantIdColumn() {
        return "tenant_id";
    }

    @Override
    public boolean ignoreTable(String tableName) {
        if (!TenantContext.isTenantScoped()) {
            return true;
        }
        return TenantContext.isIgnoredTable(tableName);
    }
}
