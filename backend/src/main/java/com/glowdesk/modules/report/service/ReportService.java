package com.glowdesk.modules.report.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.appointment.entity.AppAppointment;
import com.glowdesk.modules.appointment.mapper.AppAppointmentMapper;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.entity.CrmVisitTask;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.crm.mapper.CrmVisitTaskMapper;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.mapper.EmpEmployeeMapper;
import com.glowdesk.modules.finance.entity.FinCommissionRecord;
import com.glowdesk.modules.finance.mapper.FinCommissionRecordMapper;
import com.glowdesk.modules.finance.service.FinanceService;
import com.glowdesk.modules.inventory.entity.InvStock;
import com.glowdesk.modules.inventory.mapper.InvStockMapper;
import com.glowdesk.modules.member.entity.MemLevel;
import com.glowdesk.modules.member.mapper.MemLevelMapper;
import com.glowdesk.modules.order.entity.OrdOrder;
import com.glowdesk.modules.order.entity.OrdOrderItem;
import com.glowdesk.modules.order.entity.OrdOrderItemStaff;
import com.glowdesk.modules.order.mapper.OrdOrderItemMapper;
import com.glowdesk.modules.order.mapper.OrdOrderItemStaffMapper;
import com.glowdesk.modules.order.mapper.OrdOrderMapper;
import com.glowdesk.modules.payment.entity.PayTransaction;
import com.glowdesk.modules.payment.mapper.PayTransactionMapper;
import com.glowdesk.modules.report.entity.RptDailySummary;
import com.glowdesk.modules.report.mapper.RptDailySummaryMapper;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final FinanceService financeService;
    private final OrdOrderMapper orderMapper;
    private final OrdOrderItemMapper orderItemMapper;
    private final OrdOrderItemStaffMapper itemStaffMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmVisitTaskMapper visitTaskMapper;
    private final AppAppointmentMapper appointmentMapper;
    private final PayTransactionMapper payTxMapper;
    private final FinCommissionRecordMapper commissionRecordMapper;
    private final InvStockMapper stockMapper;
    private final MemLevelMapper levelMapper;
    private final EmpEmployeeMapper employeeMapper;
    private final TenStoreMapper storeMapper;
    private final RptDailySummaryMapper summaryMapper;

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    // ======================== 经营驾驶舱 ========================

    public Map<String, Object> dashboard(Long storeId, Integer days) {
        LocalDate today = TimeUtils.today();
        int trendDays = days == null ? 7 : Math.max(1, Math.min(days, 60));
        OffsetDateTime todayStart = TimeUtils.startOfDay(today);
        OffsetDateTime tomorrowStart = todayStart.plusDays(1);
        YearMonth month = YearMonth.from(today);
        OffsetDateTime monthStart = TimeUtils.startOfMonth(month);
        OffsetDateTime monthEnd = TimeUtils.endOfMonth(month);

        Map<String, Object> todayMetrics = financeService.computeMetrics(storeId, todayStart, tomorrowStart);
        Map<String, Object> monthMetrics = financeService.computeMetrics(storeId, monthStart, monthEnd);

        // 今日预约
        List<AppAppointment> todayApps = appointmentMapper.selectList(new LambdaQueryWrapper<AppAppointment>()
                .eq(storeId != null, AppAppointment::getStoreId, storeId)
                .eq(AppAppointment::getAppointDate, today));
        long completedApps = todayApps.stream().filter(a -> "COMPLETED".equals(a.getStatus())).count();
        long pendingApps = todayApps.stream().filter(a -> Set.of("PENDING", "CONFIRMED").contains(a.getStatus())).count();
        Map<String, Long> appStatus = todayApps.stream()
                .collect(Collectors.groupingBy(a -> a.getStatus() == null ? "UNKNOWN" : a.getStatus(), LinkedHashMap::new, Collectors.counting()));

        // 今日新客、消费客户数
        List<CrmCustomer> newCustomers = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                .eq(storeId != null, CrmCustomer::getStoreId, storeId)
                .ge(CrmCustomer::getRegisterAt, todayStart).lt(CrmCustomer::getRegisterAt, tomorrowStart));
        List<OrdOrder> todayPaidOrders = orderMapper.selectList(new LambdaQueryWrapper<OrdOrder>()
                .eq(storeId != null, OrdOrder::getStoreId, storeId)
                .in(OrdOrder::getStatus, List.of("PAID", "PARTIAL_REFUNDED", "REFUNDED"))
                .ge(OrdOrder::getPaidAt, todayStart).lt(OrdOrder::getPaidAt, tomorrowStart));
        long todayCustomerCount = todayPaidOrders.stream().map(OrdOrder::getCustomerId).filter(Objects::nonNull).distinct().count();

        Map<String, Object> todayResp = new LinkedHashMap<>(todayMetrics);
        todayResp.put("newCustomers", newCustomers.size());
        todayResp.put("customerCount", todayCustomerCount);
        todayResp.put("appointmentCount", todayApps.size());
        todayResp.put("completedAppointments", completedApps);
        todayResp.put("pendingAppointments", pendingApps);

        // 近 N 日趋势
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = trendDays - 1; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            OffsetDateTime s = TimeUtils.startOfDay(d);
            Map<String, Object> m = financeService.computeMetrics(storeId, s, s.plusDays(1));
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", d.toString());
            point.put("revenue", m.get("revenue"));
            point.put("orderCount", m.get("orderCount"));
            point.put("rechargeAmount", m.get("rechargeAmount"));
            point.put("refundAmount", m.get("refundAmount"));
            trend.add(point);
        }

        // 本月项目排行
        OffsetDateTime rangeStart = monthStart;
        OffsetDateTime rangeEnd = monthEnd.isAfter(tomorrowStart) ? tomorrowStart : monthEnd;
        List<OrdOrder> periodOrders = orderMapper.selectList(new LambdaQueryWrapper<OrdOrder>()
                .eq(storeId != null, OrdOrder::getStoreId, storeId)
                .in(OrdOrder::getStatus, List.of("PAID", "PARTIAL_REFUNDED", "REFUNDED"))
                .ge(OrdOrder::getPaidAt, rangeStart).lt(OrdOrder::getPaidAt, rangeEnd));
        List<Long> periodOrderIds = periodOrders.stream().map(OrdOrder::getId).toList();
        List<OrdOrderItem> periodItems = periodOrderIds.isEmpty() ? List.of()
                : orderItemMapper.selectList(new LambdaQueryWrapper<OrdOrderItem>().in(OrdOrderItem::getOrderId, periodOrderIds));

        Map<String, BigDecimal> svcAmount = new LinkedHashMap<>();
        Map<String, Integer> svcQty = new LinkedHashMap<>();
        for (OrdOrderItem it : periodItems) {
            String key = it.getItemName();
            svcAmount.merge(key, nz(it.getActualAmount()), BigDecimal::add);
            svcQty.merge(key, it.getQuantity() == null ? 0 : it.getQuantity(), Integer::sum);
        }
        List<Map<String, Object>> topServices = svcAmount.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .limit(6)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("amount", scale(e.getValue()));
                    m.put("quantity", svcQty.getOrDefault(e.getKey(), 0));
                    return m;
                }).toList();

        // 员工业绩排行
        List<OrdOrderItemStaff> staffRows = periodItems.isEmpty() ? List.of()
                : itemStaffMapper.selectList(new LambdaQueryWrapper<OrdOrderItemStaff>()
                .in(OrdOrderItemStaff::getOrderItemId, periodItems.stream().map(OrdOrderItem::getId).toList()));
        Map<Long, BigDecimal> empAmount = new LinkedHashMap<>();
        Map<Long, String> empNames = new HashMap<>();
        for (OrdOrderItemStaff st : staffRows) {
            empAmount.merge(st.getEmployeeId(), nz(st.getActualAmount()), BigDecimal::add);
            if (st.getEmployeeName() != null) {
                empNames.put(st.getEmployeeId(), st.getEmployeeName());
            }
        }
        List<FinCommissionRecord> periodCommissions = commissionRecordMapper.selectList(new LambdaQueryWrapper<FinCommissionRecord>()
                .ge(FinCommissionRecord::getCreatedAt, rangeStart).lt(FinCommissionRecord::getCreatedAt, rangeEnd)
                .eq(storeId != null, FinCommissionRecord::getStoreId, storeId));
        Map<Long, BigDecimal> empCommission = periodCommissions.stream()
                .collect(Collectors.groupingBy(FinCommissionRecord::getEmployeeId,
                        Collectors.reducing(BigDecimal.ZERO, r -> nz(r.getCommissionAmount()), BigDecimal::add)));
        for (FinCommissionRecord r : periodCommissions) {
            if (r.getEmployeeId() != null && !empNames.containsKey(r.getEmployeeId())) {
                empNames.put(r.getEmployeeId(), null);
            }
        }
        Set<Long> missingEmp = empNames.entrySet().stream().filter(e -> e.getValue() == null).map(Map.Entry::getKey).collect(Collectors.toSet());
        if (!missingEmp.isEmpty()) {
            employeeMapper.selectBatchIds(missingEmp).forEach(e -> empNames.put(e.getId(), e.getName()));
        }
        List<Map<String, Object>> topEmployees = empAmount.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .limit(6)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("employeeId", e.getKey());
                    m.put("employeeName", empNames.get(e.getKey()));
                    m.put("amount", scale(e.getValue()));
                    m.put("commission", scale(empCommission.getOrDefault(e.getKey(), BigDecimal.ZERO)));
                    return m;
                }).toList();

        // 支付渠道分布
        List<PayTransaction> payTxs = payTxMapper.selectList(new LambdaQueryWrapper<PayTransaction>()
                .eq(storeId != null, PayTransaction::getStoreId, storeId)
                .eq(PayTransaction::getDirection, "PAY")
                .ge(PayTransaction::getCreatedAt, rangeStart).lt(PayTransaction::getCreatedAt, rangeEnd));
        Map<String, BigDecimal> channelMap = new LinkedHashMap<>();
        for (PayTransaction t : payTxs) {
            channelMap.merge(t.getChannel(), nz(t.getAmount()), BigDecimal::add);
        }
        List<Map<String, Object>> paymentChannels = channelMap.entrySet().stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("channel", e.getKey());
                    m.put("amount", scale(e.getValue()));
                    return m;
                }).toList();

        // 会员等级分布
        List<CrmCustomer> allCustomers = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                .eq(storeId != null, CrmCustomer::getStoreId, storeId));
        Map<Long, Long> levelCount = allCustomers.stream().filter(c -> c.getLevelId() != null)
                .collect(Collectors.groupingBy(CrmCustomer::getLevelId, Collectors.counting()));
        List<MemLevel> levels = levelMapper.selectList(new LambdaQueryWrapper<MemLevel>().orderByAsc(MemLevel::getRank));
        List<Map<String, Object>> levelDistribution = new ArrayList<>();
        for (MemLevel lv : levels) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("levelId", lv.getId());
            m.put("levelName", lv.getLevelName());
            m.put("color", lv.getColor());
            m.put("count", levelCount.getOrDefault(lv.getId(), 0L));
            levelDistribution.add(m);
        }

        // 低库存 & 待回访
        List<InvStock> stocks = stockMapper.selectList(new LambdaQueryWrapper<InvStock>()
                .eq(storeId != null, InvStock::getStoreId, storeId));
        long lowStockCount = stocks.stream().filter(s -> (s.getQuantity() == null ? 0 : s.getQuantity()) <= (s.getSafetyStock() == null ? 0 : s.getSafetyStock())).count();
        Long pendingVisitTasks = visitTaskMapper.selectCount(new LambdaQueryWrapper<CrmVisitTask>()
                .eq(CrmVisitTask::getStatus, "PENDING")
                .eq(storeId != null, CrmVisitTask::getStoreId, storeId));

        // 最近订单
        List<OrdOrder> recent = orderMapper.selectList(new LambdaQueryWrapper<OrdOrder>()
                .eq(storeId != null, OrdOrder::getStoreId, storeId)
                .orderByDesc(OrdOrder::getId).last("LIMIT 6"));
        List<Map<String, Object>> recentOrders = recent.stream().map(o -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", o.getId());
            m.put("orderNo", o.getOrderNo());
            m.put("customerName", o.getCustomerName());
            m.put("receivableAmount", o.getReceivableAmount());
            m.put("paidAmount", o.getPaidAmount());
            m.put("status", o.getStatus());
            m.put("createdAt", o.getCreatedAt());
            return m;
        }).toList();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("storeId", storeId);
        resp.put("today", todayResp);
        resp.put("month", monthMetrics);
        resp.put("trend", trend);
        resp.put("topServices", topServices);
        resp.put("topEmployees", topEmployees);
        resp.put("paymentChannels", paymentChannels);
        resp.put("appointmentStatus", appStatus);
        resp.put("levelDistribution", levelDistribution);
        resp.put("totalCustomers", allCustomers.size());
        resp.put("lowStockCount", lowStockCount);
        resp.put("pendingVisitTasks", pendingVisitTasks);
        resp.put("recentOrders", recentOrders);
        return resp;
    }

    // ======================== 财务报表 ========================

    public Map<String, Object> financeReport(LocalDate startDate, LocalDate endDate, Long storeId) {
        LocalDate today = TimeUtils.today();
        LocalDate end = endDate == null ? today : endDate;
        LocalDate start = startDate == null ? end.withDayOfMonth(1) : startDate;
        if (end.isBefore(start)) {
            throw new BizException(400, "结束日期不能早于开始日期");
        }
        if (start.plusDays(366).isBefore(end)) {
            throw new BizException(400, "报表区间不能超过一年");
        }
        OffsetDateTime from = TimeUtils.startOfDay(start);
        OffsetDateTime to = TimeUtils.endOfDay(end);
        Map<String, Object> summary = financeService.computeMetrics(storeId, from, to);

        // 按日趋势 + 渠道 + 品类构成
        List<Map<String, Object>> trend = new ArrayList<>();
        Map<String, BigDecimal> channelMap = new LinkedHashMap<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            OffsetDateTime ds = TimeUtils.startOfDay(d);
            Map<String, Object> m = financeService.computeMetrics(storeId, ds, ds.plusDays(1));
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", d.toString());
            point.put("revenue", m.get("revenue"));
            point.put("paidAmount", m.get("paidAmount"));
            point.put("refundAmount", m.get("refundAmount"));
            point.put("rechargeAmount", m.get("rechargeAmount"));
            point.put("orderCount", m.get("orderCount"));
            point.put("cashInflow", m.get("cashInflow"));
            trend.add(point);
        }
        List<PayTransaction> payTxs = payTxMapper.selectList(new LambdaQueryWrapper<PayTransaction>()
                .eq(storeId != null, PayTransaction::getStoreId, storeId)
                .eq(PayTransaction::getDirection, "PAY")
                .ge(PayTransaction::getCreatedAt, from).lt(PayTransaction::getCreatedAt, to.plusSeconds(1)));
        for (PayTransaction t : payTxs) {
            channelMap.merge(t.getChannel(), nz(t.getAmount()), BigDecimal::add);
        }
        List<Map<String, Object>> channels = channelMap.entrySet().stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("channel", e.getKey());
            m.put("amount", scale(e.getValue()));
            return m;
        }).toList();

        List<OrdOrder> paidOrders = orderMapper.selectList(new LambdaQueryWrapper<OrdOrder>()
                .eq(storeId != null, OrdOrder::getStoreId, storeId)
                .in(OrdOrder::getStatus, List.of("PAID", "PARTIAL_REFUNDED", "REFUNDED"))
                .ge(OrdOrder::getPaidAt, from).lt(OrdOrder::getPaidAt, to.plusSeconds(1)));
        List<Long> orderIds = paidOrders.stream().map(OrdOrder::getId).toList();
        List<OrdOrderItem> items = orderIds.isEmpty() ? List.of()
                : orderItemMapper.selectList(new LambdaQueryWrapper<OrdOrderItem>().in(OrdOrderItem::getOrderId, orderIds));
        Map<String, BigDecimal> typeAmount = new LinkedHashMap<>();
        typeAmount.put("SERVICE", BigDecimal.ZERO);
        typeAmount.put("GOODS", BigDecimal.ZERO);
        for (OrdOrderItem it : items) {
            BigDecimal net = nz(it.getActualAmount()).subtract(nz(it.getRefundedAmount()));
            typeAmount.merge(it.getItemType(), net, BigDecimal::add);
        }
        List<Map<String, Object>> revenueComposition = typeAmount.entrySet().stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", e.getKey());
            m.put("amount", scale(e.getValue()));
            return m;
        }).toList();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("startDate", start);
        resp.put("endDate", end);
        resp.put("summary", summary);
        resp.put("trend", trend);
        resp.put("channels", channels);
        resp.put("revenueComposition", revenueComposition);
        return resp;
    }

    // ======================== 日汇总刷新 ========================

    public PageResult<RptDailySummary> dailySummaries(LocalDate dateFrom, LocalDate dateTo, Long storeId, long page, long size) {
        LambdaQueryWrapper<RptDailySummary> qw = new LambdaQueryWrapper<RptDailySummary>()
                .eq(storeId != null, RptDailySummary::getStoreId, storeId)
                .ge(dateFrom != null, RptDailySummary::getStatDate, dateFrom)
                .le(dateTo != null, RptDailySummary::getStatDate, dateTo)
                .orderByDesc(RptDailySummary::getStatDate);
        Page<RptDailySummary> p = summaryMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    @Transactional(rollbackFor = Exception.class)
    public RptDailySummary refreshDaily(Long storeId, LocalDate date) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null || storeId == null || date == null) {
            return null;
        }
        OffsetDateTime start = TimeUtils.startOfDay(date);
        OffsetDateTime end = start.plusDays(1);
        Map<String, Object> m = financeService.computeMetrics(storeId, start, end);
        List<OrdOrder> paidOrders = orderMapper.selectList(new LambdaQueryWrapper<OrdOrder>()
                .eq(OrdOrder::getStoreId, storeId)
                .in(OrdOrder::getStatus, List.of("PAID", "PARTIAL_REFUNDED", "REFUNDED"))
                .ge(OrdOrder::getPaidAt, start).lt(OrdOrder::getPaidAt, end));
        long customerCount = paidOrders.stream().map(OrdOrder::getCustomerId).filter(Objects::nonNull).distinct().count();
        Long newCustomers = customerMapper.selectCount(new LambdaQueryWrapper<CrmCustomer>()
                .eq(CrmCustomer::getStoreId, storeId)
                .ge(CrmCustomer::getRegisterAt, start).lt(CrmCustomer::getRegisterAt, end));

        RptDailySummary summary = summaryMapper.selectOne(new LambdaQueryWrapper<RptDailySummary>()
                .eq(RptDailySummary::getStoreId, storeId)
                .eq(RptDailySummary::getStatDate, date).last("LIMIT 1"));
        boolean isNew = summary == null;
        if (isNew) {
            summary = new RptDailySummary();
            summary.setTenantId(tenantId);
            summary.setStoreId(storeId);
            summary.setStatDate(date);
        }
        summary.setRevenue((BigDecimal) m.get("revenue"));
        summary.setOrderCount((Integer) m.get("orderCount"));
        summary.setCustomerCount((int) customerCount);
        summary.setNewCustomers(newCustomers == null ? 0 : newCustomers.intValue());
        summary.setRechargeAmount((BigDecimal) m.get("rechargeAmount"));
        summary.setRefundAmount((BigDecimal) m.get("refundAmount"));
        summary.setMemberBalanceConsume((BigDecimal) m.get("balanceConsume"));
        summary.setAvgOrderAmount((BigDecimal) m.get("avgOrderAmount"));
        summary.setGoodsCost((BigDecimal) m.get("goodsCost"));
        summary.setCommissionAmount((BigDecimal) m.get("commissionAmount"));
        summary.setGrossProfit((BigDecimal) m.get("grossProfit"));
        if (isNew) {
            summaryMapper.insert(summary);
        } else {
            summaryMapper.updateById(summary);
        }
        return summary;
    }

    @Transactional(rollbackFor = Exception.class)
    public int refreshAllStores(LocalDate date) {
        LocalDate d = date == null ? TimeUtils.today() : date;
        List<TenStore> stores = storeMapper.selectList(null);
        int n = 0;
        for (TenStore store : stores) {
            if (refreshDaily(store.getId(), d) != null) {
                n++;
            }
        }
        return n;
    }
}
