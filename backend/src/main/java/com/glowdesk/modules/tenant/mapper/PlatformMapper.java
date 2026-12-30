package com.glowdesk.modules.tenant.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 平台级跨租户统计（仅平台管理接口使用）
 */
@Mapper
public interface PlatformMapper {

    @Select("SELECT COUNT(*) FROM ten_tenant WHERE deleted = FALSE")
    long countTenants();

    @Select("SELECT COUNT(*) FROM ten_tenant WHERE deleted = FALSE AND status = #{status}")
    long countTenantsByStatus(@Param("status") String status);

    @Select("SELECT COUNT(*) FROM ten_store WHERE deleted = FALSE")
    long countStores();

    @Select("SELECT COUNT(*) FROM emp_employee WHERE deleted = FALSE")
    long countEmployees();

    @Select("SELECT COUNT(*) FROM crm_customer WHERE deleted = FALSE")
    long countCustomers();

    @Select("SELECT COUNT(*) FROM ord_order WHERE status NOT IN ('HOLD','CANCELLED')")
    long countOrders();

    @Select("SELECT COALESCE(SUM(paid_amount - refunded_amount), 0) FROM ord_order WHERE status IN ('PAID','PARTIAL_REFUNDED','REFUNDED')")
    BigDecimal sumGmv();

    @Select("SELECT COALESCE(SUM(amount), 0) FROM ten_subscription")
    BigDecimal sumSubscriptionRevenue();

    @Select("SELECT COALESCE(SUM(amount), 0) FROM mem_card_transaction WHERE tx_type = 'RECHARGE'")
    BigDecimal sumRecharge();

    @Select("SELECT COALESCE(SUM(balance), 0) FROM mem_card WHERE status = 'ACTIVE'")
    BigDecimal sumBalance();

    @Select("SELECT p.plan_name AS \"planName\", COUNT(t.id) AS \"count\" FROM ten_plan p " +
            "LEFT JOIN ten_tenant t ON t.plan_id = p.id AND t.deleted = FALSE " +
            "GROUP BY p.id, p.plan_name, p.sort_order ORDER BY p.sort_order")
    List<Map<String, Object>> planDistribution();

    @Select("SELECT TO_CHAR(created_at AT TIME ZONE 'Asia/Shanghai', 'YYYY-MM') AS month, COUNT(*) AS count " +
            "FROM ten_tenant WHERE deleted = FALSE AND created_at >= #{from} GROUP BY 1 ORDER BY 1")
    List<Map<String, Object>> tenantTrend(@Param("from") OffsetDateTime from);
}
