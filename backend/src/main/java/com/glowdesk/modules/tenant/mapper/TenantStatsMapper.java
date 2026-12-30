package com.glowdesk.modules.tenant.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

/**
 * 平台侧统计查询（跨租户聚合，仅由平台管理接口在受控参数下调用）
 */
@Mapper
public interface TenantStatsMapper {

    @Select("SELECT COUNT(*) FROM ten_store WHERE tenant_id = #{tenantId} AND deleted = FALSE")
    long countStores(@Param("tenantId") Long tenantId);

    @Select("SELECT COUNT(*) FROM emp_employee WHERE tenant_id = #{tenantId} AND deleted = FALSE")
    long countEmployees(@Param("tenantId") Long tenantId);

    @Select("SELECT COUNT(*) FROM sys_user WHERE tenant_id = #{tenantId} AND deleted = FALSE")
    long countUsers(@Param("tenantId") Long tenantId);

    @Select("SELECT COUNT(*) FROM crm_customer WHERE tenant_id = #{tenantId} AND deleted = FALSE")
    long countCustomers(@Param("tenantId") Long tenantId);

    @Select("SELECT COUNT(*) FROM ord_order WHERE tenant_id = #{tenantId} AND status NOT IN ('HOLD','CANCELLED')")
    long countOrders(@Param("tenantId") Long tenantId);

    @Select("SELECT COALESCE(SUM(paid_amount - refunded_amount), 0) FROM ord_order WHERE tenant_id = #{tenantId} AND status IN ('PAID','PARTIAL_REFUNDED','REFUNDED')")
    BigDecimal sumRevenue(@Param("tenantId") Long tenantId);

    @Select("SELECT COALESCE(SUM(amount), 0) FROM mem_card_transaction WHERE tenant_id = #{tenantId} AND tx_type = 'RECHARGE'")
    BigDecimal sumRecharge(@Param("tenantId") Long tenantId);

    @Select("SELECT COALESCE(SUM(balance), 0) FROM mem_card WHERE tenant_id = #{tenantId} AND status = 'ACTIVE'")
    BigDecimal sumBalance(@Param("tenantId") Long tenantId);

    @Select("SELECT COUNT(*) FROM ten_tenant WHERE plan_id = #{planId} AND deleted = FALSE")
    long countTenantsByPlan(@Param("planId") Long planId);
}
