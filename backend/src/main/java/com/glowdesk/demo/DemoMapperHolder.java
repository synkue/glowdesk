package com.glowdesk.demo;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.employee.mapper.EmpCommissionRuleMapper;
import com.glowdesk.modules.finance.mapper.FinCommissionRecordMapper;
import com.glowdesk.modules.marketing.mapper.MktCouponMapper;
import com.glowdesk.modules.marketing.mapper.MktCouponUserMapper;
import com.glowdesk.modules.order.mapper.OrdOrderMapper;
import com.glowdesk.modules.payment.mapper.PayTransactionMapper;
import com.glowdesk.modules.service.entity.SvcService;
import com.glowdesk.modules.service.mapper.SvcServiceMapper;
import com.glowdesk.modules.tenant.mapper.TenTenantMapper;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 演示数据初始化所需的 Mapper 集合（避免 DemoDataSeeder 构造参数过多）
 */
@Component
@RequiredArgsConstructor
public class DemoMapperHolder {
    final TenTenantMapper tenantMapper;
    final TenStoreMapper storeMapper;
    final SvcServiceMapper serviceMapper;
    final EmpCommissionRuleMapper ruleMapper;
    final MktCouponMapper couponMapper;
    final MktCouponUserMapper couponUserMapper;
    final CrmCustomerMapper customerMapper;
    final OrdOrderMapper orderMapper;
    final PayTransactionMapper payTxMapper;
    final FinCommissionRecordMapper commissionRecordMapper;

    List<SvcService> serviceSelectAll() {
        return serviceMapper.selectList(new LambdaQueryWrapper<SvcService>().orderByAsc(SvcService::getId));
    }
}
