package com.glowdesk.modules.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.employee.entity.EmpCommissionRule;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.mapper.EmpCommissionRuleMapper;
import com.glowdesk.modules.employee.mapper.EmpEmployeeMapper;
import com.glowdesk.modules.finance.dto.CommissionAdjustRequest;
import com.glowdesk.modules.finance.dto.CommissionRuleSaveRequest;
import com.glowdesk.modules.finance.entity.FinCommissionAdjust;
import com.glowdesk.modules.finance.entity.FinCommissionRecord;
import com.glowdesk.modules.finance.entity.FinCommissionSettlement;
import com.glowdesk.modules.finance.entity.FinCommissionSettlementItem;
import com.glowdesk.modules.finance.entity.FinSettlement;
import com.glowdesk.modules.finance.mapper.FinCommissionAdjustMapper;
import com.glowdesk.modules.finance.mapper.FinCommissionRecordMapper;
import com.glowdesk.modules.finance.mapper.FinCommissionSettlementItemMapper;
import com.glowdesk.modules.finance.mapper.FinCommissionSettlementMapper;
import com.glowdesk.modules.finance.mapper.FinSettlementMapper;
import com.glowdesk.modules.inventory.entity.InvProduct;
import com.glowdesk.modules.inventory.mapper.InvProductMapper;
import com.glowdesk.modules.member.entity.MemCardTransaction;
import com.glowdesk.modules.member.mapper.MemCardTransactionMapper;
import com.glowdesk.modules.order.entity.OrdOrder;
import com.glowdesk.modules.order.entity.OrdOrderItem;
import com.glowdesk.modules.order.mapper.OrdOrderItemMapper;
import com.glowdesk.modules.order.mapper.OrdOrderMapper;
import com.glowdesk.modules.payment.entity.PayRefund;
import com.glowdesk.modules.payment.entity.PayTransaction;
import com.glowdesk.modules.payment.mapper.PayRefundMapper;
import com.glowdesk.modules.payment.mapper.PayTransactionMapper;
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
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FinanceService {

    private final EmpCommissionRuleMapper ruleMapper;
    private final EmpEmployeeMapper employeeMapper;
    private final FinCommissionRecordMapper recordMapper;
    private final FinCommissionAdjustMapper adjustMapper;
    private final FinCommissionSettlementMapper settlementMapper;
    private final FinCommissionSettlementItemMapper settlementItemMapper;
    private final FinSettlementMapper financeSettlementMapper;
    private final OrdOrderMapper orderMapper;
    private final OrdOrderItemMapper orderItemMapper;
    private final InvProductMapper productMapper;
    private final PayTransactionMapper payTxMapper;
    private final PayRefundMapper refundMapper;
    private final MemCardTransactionMapper cardTxMapper;
    private final TenStoreMapper storeMapper;

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    // ======================== 提成规则 ========================

    public PageResult<EmpCommissionRule> rulePage(String keyword, Long employeeId, Integer status, long page, long size) {
        LambdaQueryWrapper<EmpCommissionRule> qw = new LambdaQueryWrapper<EmpCommissionRule>()
                .like(StringUtils.hasText(keyword), EmpCommissionRule::getRuleName, keyword)
                .eq(employeeId != null, EmpCommissionRule::getEmployeeId, employeeId)
                .eq(status != null, EmpCommissionRule::getStatus, status)
                .orderByDesc(EmpCommissionRule::getPriority).orderByDesc(EmpCommissionRule::getId);
        Page<EmpCommissionRule> p = ruleMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    @Transactional(rollbackFor = Exception.class)
    public EmpCommissionRule saveRule(Long id, CommissionRuleSaveRequest req) {
        if (req.getEmployeeId() != null && employeeMapper.selectById(req.getEmployeeId()) == null) {
            throw new BizException(404, "员工不存在");
        }
        String targetType = StringUtils.hasText(req.getTargetType()) ? req.getTargetType().trim().toUpperCase() : "ALL";
        if (!Set.of("ALL", "SERVICE", "GOODS", "CATEGORY").contains(targetType)) {
            throw new BizException(400, "不支持的提成适用范围");
        }
        if (!"ALL".equals(targetType) && req.getTargetId() == null) {
            throw new BizException(400, "请选择提成适用的项目/分类");
        }
        EmpCommissionRule rule = id == null ? new EmpCommissionRule() : ruleMapper.selectById(id);
        if (rule == null) {
            throw new BizException(404, "提成规则不存在");
        }
        rule.setRuleName(req.getRuleName().trim());
        rule.setRuleType(StringUtils.hasText(req.getRuleType()) ? req.getRuleType().trim().toUpperCase() : "PERCENT");
        rule.setTargetType(targetType);
        rule.setTargetId("ALL".equals(targetType) ? null : req.getTargetId());
        rule.setEmployeeId(req.getEmployeeId());
        rule.setRate(nz(req.getRate()).setScale(4, RoundingMode.HALF_UP));
        rule.setFixedAmount(scale(req.getFixedAmount()));
        rule.setTiers(req.getTiers());
        rule.setPriority(req.getPriority() == null ? 10 : req.getPriority());
        rule.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        if (id == null) {
            rule.setTenantId(TenantContext.getTenantId());
            ruleMapper.insert(rule);
        } else {
            ruleMapper.updateById(rule);
        }
        return rule;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRule(Long id) {
        EmpCommissionRule rule = ruleMapper.selectById(id);
        if (rule == null) {
            throw new BizException(404, "提成规则不存在");
        }
        ruleMapper.deleteById(id);
    }

    // ======================== 提成流水与业绩 ========================

    public PageResult<Map<String, Object>> recordPage(Long employeeId, String status, Long storeId,
                                                      LocalDate dateFrom, LocalDate dateTo, long page, long size) {
        LambdaQueryWrapper<FinCommissionRecord> qw = new LambdaQueryWrapper<FinCommissionRecord>()
                .eq(employeeId != null, FinCommissionRecord::getEmployeeId, employeeId)
                .eq(StringUtils.hasText(status), FinCommissionRecord::getStatus, status)
                .eq(storeId != null, FinCommissionRecord::getStoreId, storeId)
                .ge(dateFrom != null, FinCommissionRecord::getCreatedAt, dateFrom == null ? null : TimeUtils.startOfDay(dateFrom))
                .lt(dateTo != null, FinCommissionRecord::getCreatedAt, dateTo == null ? null : TimeUtils.endOfDay(dateTo))
                .orderByDesc(FinCommissionRecord::getId);
        Page<FinCommissionRecord> p = recordMapper.selectPage(new Page<>(page, size), qw);
        Map<Long, EmpEmployee> empMap = employeeMap(p.getRecords().stream().map(FinCommissionRecord::getEmployeeId).collect(Collectors.toSet()));
        Map<Long, OrdOrder> orderMap = orderMap(p.getRecords().stream().map(FinCommissionRecord::getOrderId).collect(Collectors.toSet()));
        List<Map<String, Object>> records = new ArrayList<>();
        for (FinCommissionRecord r : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("storeId", r.getStoreId());
            m.put("employeeId", r.getEmployeeId());
            EmpEmployee emp = empMap.get(r.getEmployeeId());
            m.put("employeeName", emp == null ? null : emp.getName());
            m.put("orderId", r.getOrderId());
            OrdOrder order = orderMap.get(r.getOrderId());
            m.put("orderNo", order == null ? null : order.getOrderNo());
            m.put("orderItemId", r.getOrderItemId());
            m.put("ruleId", r.getRuleId());
            m.put("ruleName", r.getRuleName());
            m.put("baseAmount", r.getBaseAmount());
            m.put("rate", r.getRate());
            m.put("fixedAmount", r.getFixedAmount());
            m.put("commissionAmount", r.getCommissionAmount());
            m.put("status", r.getStatus());
            m.put("settlementId", r.getSettlementId());
            m.put("createdAt", r.getCreatedAt());
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    /**
     * 员工业绩：按员工汇总指定日期范围内的服务/商品实收与提成
     */
    public Map<String, Object> performance(LocalDate startDate, LocalDate endDate, Long storeId) {
        LocalDate start = startDate == null ? TimeUtils.today().withDayOfMonth(1) : startDate;
        LocalDate end = endDate == null ? TimeUtils.today() : endDate;
        if (end.isBefore(start)) {
            throw new BizException(400, "结束日期不能早于开始日期");
        }
        OffsetDateTime from = TimeUtils.startOfDay(start);
        OffsetDateTime to = TimeUtils.endOfDay(end);
        List<FinCommissionRecord> records = recordMapper.selectList(new LambdaQueryWrapper<FinCommissionRecord>()
                .eq(storeId != null, FinCommissionRecord::getStoreId, storeId)
                .ge(FinCommissionRecord::getCreatedAt, from).lt(FinCommissionRecord::getCreatedAt, to));
        Map<Long, List<FinCommissionRecord>> byEmp = records.stream().collect(Collectors.groupingBy(FinCommissionRecord::getEmployeeId));
        Map<Long, EmpEmployee> empMap = employeeMap(byEmp.keySet());
        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal totalBase = BigDecimal.ZERO;
        BigDecimal totalCommission = BigDecimal.ZERO;
        for (Map.Entry<Long, List<FinCommissionRecord>> e : byEmp.entrySet()) {
            List<FinCommissionRecord> list = e.getValue();
            BigDecimal base = list.stream().map(r -> nz(r.getBaseAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal commission = list.stream().map(r -> nz(r.getCommissionAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
            long orderCount = list.stream().map(FinCommissionRecord::getOrderId).filter(Objects::nonNull).distinct().count();
            long itemCount = list.stream().map(FinCommissionRecord::getOrderItemId).filter(Objects::nonNull).distinct().count();
            EmpEmployee emp = empMap.get(e.getKey());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", e.getKey());
            row.put("employeeName", emp == null ? null : emp.getName());
            row.put("position", emp == null ? null : emp.getPosition());
            row.put("baseAmount", scale(base));
            row.put("commissionAmount", scale(commission));
            row.put("orderCount", orderCount);
            row.put("itemCount", itemCount);
            rows.add(row);
            totalBase = totalBase.add(base);
            totalCommission = totalCommission.add(commission);
        }
        rows.sort((a, b) -> ((BigDecimal) b.get("commissionAmount")).compareTo((BigDecimal) a.get("commissionAmount")));
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("startDate", start);
        resp.put("endDate", end);
        resp.put("totalBaseAmount", scale(totalBase));
        resp.put("totalCommissionAmount", scale(totalCommission));
        resp.put("rows", rows);
        return resp;
    }

    // ======================== 提成结算 ========================

    public PageResult<Map<String, Object>> settlementPage(String settleMonth, Long employeeId, String status, long page, long size) {
        LambdaQueryWrapper<FinCommissionSettlement> qw = new LambdaQueryWrapper<FinCommissionSettlement>()
                .eq(StringUtils.hasText(settleMonth), FinCommissionSettlement::getSettleMonth, settleMonth)
                .eq(employeeId != null, FinCommissionSettlement::getEmployeeId, employeeId)
                .eq(StringUtils.hasText(status), FinCommissionSettlement::getStatus, status)
                .orderByDesc(FinCommissionSettlement::getId);
        Page<FinCommissionSettlement> p = settlementMapper.selectPage(new Page<>(page, size), qw);
        Map<Long, EmpEmployee> empMap = employeeMap(p.getRecords().stream().map(FinCommissionSettlement::getEmployeeId).collect(Collectors.toSet()));
        List<Map<String, Object>> records = new ArrayList<>();
        for (FinCommissionSettlement s : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("employeeId", s.getEmployeeId());
            EmpEmployee emp = empMap.get(s.getEmployeeId());
            m.put("employeeName", emp == null ? null : emp.getName());
            m.put("settleMonth", s.getSettleMonth());
            m.put("totalCommission", s.getTotalCommission());
            m.put("adjustmentTotal", s.getAdjustmentTotal());
            m.put("payableAmount", s.getPayableAmount());
            m.put("status", s.getStatus());
            m.put("approvedBy", s.getApprovedBy());
            m.put("approvedAt", s.getApprovedAt());
            m.put("paidAt", s.getPaidAt());
            m.put("remark", s.getRemark());
            m.put("createdAt", s.getCreatedAt());
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    public Map<String, Object> settlementDetail(Long id) {
        FinCommissionSettlement s = settlementMapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "提成结算单不存在");
        }
        List<FinCommissionSettlementItem> items = settlementItemMapper.selectList(new LambdaQueryWrapper<FinCommissionSettlementItem>()
                .eq(FinCommissionSettlementItem::getSettlementId, id));
        EmpEmployee emp = employeeMapper.selectById(s.getEmployeeId());
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("settlement", s);
        resp.put("employeeName", emp == null ? null : emp.getName());
        resp.put("items", items);
        return resp;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<FinCommissionSettlement> generateSettlements(String settleMonth) {
        YearMonth month;
        try {
            month = StringUtils.hasText(settleMonth) ? YearMonth.parse(settleMonth) : YearMonth.now(TimeUtils.ZONE);
        } catch (DateTimeParseException ex) {
            throw new BizException(400, "结算月份格式应为 yyyy-MM");
        }
        String monthStr = month.toString();
        OffsetDateTime end = TimeUtils.endOfMonth(month);
        List<FinCommissionRecord> records = recordMapper.selectList(new LambdaQueryWrapper<FinCommissionRecord>()
                .eq(FinCommissionRecord::getStatus, "PENDING")
                .isNull(FinCommissionRecord::getSettlementId)
                .lt(FinCommissionRecord::getCreatedAt, end));
        List<FinCommissionAdjust> adjusts = adjustMapper.selectList(new LambdaQueryWrapper<FinCommissionAdjust>()
                .isNull(FinCommissionAdjust::getSettlementId)
                .lt(FinCommissionAdjust::getCreatedAt, end));
        Set<Long> empIds = new LinkedHashSet<>();
        records.forEach(r -> empIds.add(r.getEmployeeId()));
        adjusts.forEach(a -> empIds.add(a.getEmployeeId()));
        List<FinCommissionSettlement> created = new ArrayList<>();
        Long tenantId = TenantContext.getTenantId();
        for (Long empId : empIds) {
            Long exist = settlementMapper.selectCount(new LambdaQueryWrapper<FinCommissionSettlement>()
                    .eq(FinCommissionSettlement::getEmployeeId, empId)
                    .eq(FinCommissionSettlement::getSettleMonth, monthStr));
            if (exist != null && exist > 0) {
                continue;
            }
            List<FinCommissionRecord> empRecords = records.stream().filter(r -> r.getEmployeeId().equals(empId)).toList();
            List<FinCommissionAdjust> empAdjusts = adjusts.stream().filter(a -> a.getEmployeeId().equals(empId)).toList();
            if (empRecords.isEmpty() && empAdjusts.isEmpty()) {
                continue;
            }
            BigDecimal totalCommission = scale(empRecords.stream().map(r -> nz(r.getCommissionAmount())).reduce(BigDecimal.ZERO, BigDecimal::add));
            BigDecimal adjustmentTotal = scale(empAdjusts.stream().map(a -> nz(a.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add));
            Long storeId = empRecords.isEmpty() ? null : empRecords.get(0).getStoreId();
            FinCommissionSettlement s = new FinCommissionSettlement();
            s.setTenantId(tenantId);
            s.setStoreId(storeId);
            s.setEmployeeId(empId);
            s.setSettleMonth(monthStr);
            s.setTotalCommission(totalCommission);
            s.setAdjustmentTotal(adjustmentTotal);
            s.setPayableAmount(scale(totalCommission.add(adjustmentTotal)));
            s.setStatus("PENDING");
            s.setCreatedBy(TenantContext.getUserId());
            settlementMapper.insert(s);

            for (FinCommissionRecord r : empRecords) {
                FinCommissionSettlementItem item = new FinCommissionSettlementItem();
                item.setTenantId(tenantId);
                item.setSettlementId(s.getId());
                item.setItemType("COMMISSION");
                item.setRefId(r.getId());
                item.setAmount(nz(r.getCommissionAmount()));
                settlementItemMapper.insert(item);
                r.setStatus("SETTLED");
                r.setSettlementId(s.getId());
                recordMapper.updateById(r);
            }
            for (FinCommissionAdjust a : empAdjusts) {
                FinCommissionSettlementItem item = new FinCommissionSettlementItem();
                item.setTenantId(tenantId);
                item.setSettlementId(s.getId());
                item.setItemType("ADJUST");
                item.setRefId(a.getId());
                item.setAmount(nz(a.getAmount()));
                settlementItemMapper.insert(item);
                a.setSettlementId(s.getId());
                adjustMapper.updateById(a);
            }
            created.add(s);
        }
        return created;
    }

    @Transactional(rollbackFor = Exception.class)
    public FinCommissionSettlement approveSettlement(Long id) {
        FinCommissionSettlement s = settlementMapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "提成结算单不存在");
        }
        if (!"PENDING".equals(s.getStatus())) {
            throw new BizException(400, "仅待审核的结算单可以审核");
        }
        s.setStatus("APPROVED");
        s.setApprovedBy(TenantContext.getUserId());
        s.setApprovedAt(TimeUtils.now());
        settlementMapper.updateById(s);
        return s;
    }

    @Transactional(rollbackFor = Exception.class)
    public FinCommissionSettlement paySettlement(Long id) {
        FinCommissionSettlement s = settlementMapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "提成结算单不存在");
        }
        if (!"APPROVED".equals(s.getStatus())) {
            throw new BizException(400, "仅已审核通过的结算单可以发放");
        }
        s.setStatus("PAID");
        s.setPaidAt(TimeUtils.now());
        settlementMapper.updateById(s);
        return s;
    }

    @Transactional(rollbackFor = Exception.class)
    public FinCommissionAdjust addAdjust(CommissionAdjustRequest req) {
        if (employeeMapper.selectById(req.getEmployeeId()) == null) {
            throw new BizException(404, "员工不存在");
        }
        if (req.getAmount() == null || req.getAmount().compareTo(BigDecimal.ZERO) == 0) {
            throw new BizException(400, "调整金额不能为 0");
        }
        FinCommissionAdjust a = new FinCommissionAdjust();
        a.setTenantId(TenantContext.getTenantId());
        a.setEmployeeId(req.getEmployeeId());
        a.setOrderId(req.getOrderId());
        a.setAdjustType("MANUAL");
        a.setAmount(scale(req.getAmount()));
        a.setReason(req.getReason());
        a.setCreatedBy(TenantContext.getUserId());
        a.setCreatedAt(TimeUtils.now());
        adjustMapper.insert(a);
        return a;
    }

    public PageResult<Map<String, Object>> adjustPage(Long employeeId, long page, long size) {
        LambdaQueryWrapper<FinCommissionAdjust> qw = new LambdaQueryWrapper<FinCommissionAdjust>()
                .eq(employeeId != null, FinCommissionAdjust::getEmployeeId, employeeId)
                .orderByDesc(FinCommissionAdjust::getId);
        Page<FinCommissionAdjust> p = adjustMapper.selectPage(new Page<>(page, size), qw);
        Map<Long, EmpEmployee> empMap = employeeMap(p.getRecords().stream().map(FinCommissionAdjust::getEmployeeId).collect(Collectors.toSet()));
        List<Map<String, Object>> records = new ArrayList<>();
        for (FinCommissionAdjust a : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("employeeId", a.getEmployeeId());
            EmpEmployee emp = empMap.get(a.getEmployeeId());
            m.put("employeeName", emp == null ? null : emp.getName());
            m.put("orderId", a.getOrderId());
            m.put("commissionRecordId", a.getCommissionRecordId());
            m.put("adjustType", a.getAdjustType());
            m.put("amount", a.getAmount());
            m.put("reason", a.getReason());
            m.put("settlementId", a.getSettlementId());
            m.put("createdAt", a.getCreatedAt());
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    // ======================== 财务指标计算 ========================

    /**
     * 计算门店在 [start, end) 区间内的财务经营指标
     */
    public Map<String, Object> computeMetrics(Long storeId, OffsetDateTime start, OffsetDateTime end) {
        List<OrdOrder> paidOrders = orderMapper.selectList(new LambdaQueryWrapper<OrdOrder>()
                .eq(storeId != null, OrdOrder::getStoreId, storeId)
                .in(OrdOrder::getStatus, List.of("PAID", "PARTIAL_REFUNDED", "REFUNDED"))
                .ge(OrdOrder::getPaidAt, start).lt(OrdOrder::getPaidAt, end));
        BigDecimal paidSum = paidOrders.stream().map(o -> nz(o.getPaidAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        int orderCount = paidOrders.size();

        BigDecimal refundAmount = refundMapper.selectList(new LambdaQueryWrapper<PayRefund>()
                        .eq(storeId != null, PayRefund::getStoreId, storeId)
                        .eq(PayRefund::getStatus, "SUCCESS")
                        .ge(PayRefund::getProcessedAt, start).lt(PayRefund::getProcessedAt, end))
                .stream().map(r -> nz(r.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal rechargeAmount = cardTxMapper.selectList(new LambdaQueryWrapper<MemCardTransaction>()
                        .eq(storeId != null, MemCardTransaction::getStoreId, storeId)
                        .eq(MemCardTransaction::getTxType, "RECHARGE")
                        .ge(MemCardTransaction::getCreatedAt, start).lt(MemCardTransaction::getCreatedAt, end))
                .stream().map(t -> nz(t.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<PayTransaction> payTxs = payTxMapper.selectList(new LambdaQueryWrapper<PayTransaction>()
                .eq(storeId != null, PayTransaction::getStoreId, storeId)
                .ge(PayTransaction::getCreatedAt, start).lt(PayTransaction::getCreatedAt, end));
        BigDecimal balanceConsume = payTxs.stream()
                .filter(t -> "PAY".equals(t.getDirection()) && "MEMBER_BALANCE".equals(t.getChannel()))
                .map(t -> nz(t.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        Set<String> cashChannels = Set.of("CASH", "WECHAT", "ALIPAY", "BANK_CARD");
        BigDecimal cashPay = payTxs.stream()
                .filter(t -> "PAY".equals(t.getDirection()) && cashChannels.contains(t.getChannel()))
                .map(t -> nz(t.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cashRefund = payTxs.stream()
                .filter(t -> "REFUND".equals(t.getDirection()) && cashChannels.contains(t.getChannel()))
                .map(t -> nz(t.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cashInflow = cashPay.subtract(cashRefund).add(rechargeAmount);

        BigDecimal commissionPositive = recordMapper.selectList(new LambdaQueryWrapper<FinCommissionRecord>()
                        .eq(storeId != null, FinCommissionRecord::getStoreId, storeId)
                        .ge(FinCommissionRecord::getCreatedAt, start).lt(FinCommissionRecord::getCreatedAt, end))
                .stream().map(r -> nz(r.getCommissionAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal commissionAdjust = adjustMapper.selectList(new LambdaQueryWrapper<FinCommissionAdjust>()
                        .eq(storeId != null, FinCommissionAdjust::getStoreId, storeId)
                        .ge(FinCommissionAdjust::getCreatedAt, start).lt(FinCommissionAdjust::getCreatedAt, end))
                .stream().map(a -> nz(a.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal commissionAmount = commissionPositive.add(commissionAdjust);

        BigDecimal goodsCost = BigDecimal.ZERO;
        if (!paidOrders.isEmpty()) {
            List<OrdOrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrdOrderItem>()
                    .in(OrdOrderItem::getOrderId, paidOrders.stream().map(OrdOrder::getId).toList())
                    .eq(OrdOrderItem::getItemType, "GOODS"));
            Set<Long> productIds = items.stream().map(OrdOrderItem::getItemId).collect(Collectors.toSet());
            Map<Long, InvProduct> productMap = productIds.isEmpty() ? Map.of()
                    : productMapper.selectBatchIds(productIds).stream().collect(Collectors.toMap(InvProduct::getId, p -> p));
            for (OrdOrderItem it : items) {
                InvProduct prod = productMap.get(it.getItemId());
                if (prod == null) {
                    continue;
                }
                int netQty = (it.getQuantity() == null ? 0 : it.getQuantity()) - (it.getRefundedQuantity() == null ? 0 : it.getRefundedQuantity());
                if (netQty > 0) {
                    goodsCost = goodsCost.add(nz(prod.getCostPrice()).multiply(BigDecimal.valueOf(netQty)));
                }
            }
        }

        BigDecimal revenue = paidSum.subtract(refundAmount);
        BigDecimal grossProfit = revenue.subtract(commissionAmount).subtract(goodsCost);
        BigDecimal avgOrder = orderCount > 0
                ? paidSum.divide(BigDecimal.valueOf(orderCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("storeId", storeId);
        m.put("start", start);
        m.put("end", end);
        m.put("revenue", scale(revenue));
        m.put("paidAmount", scale(paidSum));
        m.put("orderCount", orderCount);
        m.put("refundAmount", scale(refundAmount));
        m.put("rechargeAmount", scale(rechargeAmount));
        m.put("balanceConsume", scale(balanceConsume));
        m.put("cashInflow", scale(cashInflow));
        m.put("commissionAmount", scale(commissionAmount));
        m.put("goodsCost", scale(goodsCost));
        m.put("grossProfit", scale(grossProfit));
        m.put("avgOrderAmount", avgOrder);
        return m;
    }

    // ======================== 日结 / 月结 ========================

    public PageResult<FinSettlement> financeSettlementPage(String settleType, String period, Long storeId, long page, long size) {
        LambdaQueryWrapper<FinSettlement> qw = new LambdaQueryWrapper<FinSettlement>()
                .eq(StringUtils.hasText(settleType), FinSettlement::getSettleType, settleType)
                .eq(StringUtils.hasText(period), FinSettlement::getPeriod, period)
                .eq(storeId != null, FinSettlement::getStoreId, storeId)
                .orderByDesc(FinSettlement::getId);
        Page<FinSettlement> p = financeSettlementMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    @Transactional(rollbackFor = Exception.class)
    public List<FinSettlement> generateFinanceSettlement(String settleType, String period) {
        String type = StringUtils.hasText(settleType) ? settleType.trim().toUpperCase() : "DAY";
        if (!Set.of("DAY", "MONTH").contains(type)) {
            throw new BizException(400, "结算类型仅支持 DAY / MONTH");
        }
        OffsetDateTime start;
        OffsetDateTime end;
        String p;
        try {
            if ("DAY".equals(type)) {
                LocalDate date = StringUtils.hasText(period) ? LocalDate.parse(period) : TimeUtils.today();
                p = date.toString();
                start = TimeUtils.startOfDay(date);
                end = start.plusDays(1);
            } else {
                YearMonth month = StringUtils.hasText(period) ? YearMonth.parse(period) : YearMonth.now(TimeUtils.ZONE);
                p = month.toString();
                start = TimeUtils.startOfMonth(month);
                end = TimeUtils.endOfMonth(month);
            }
        } catch (DateTimeParseException ex) {
            throw new BizException(400, "DAY 格式 yyyy-MM-dd，MONTH 格式 yyyy-MM");
        }
        List<TenStore> stores = storeMapper.selectList(null);
        List<FinSettlement> results = new ArrayList<>();
        for (TenStore store : stores) {
            Map<String, Object> metrics = computeMetrics(store.getId(), start, end);
            FinSettlement fs = financeSettlementMapper.selectOne(new LambdaQueryWrapper<FinSettlement>()
                    .eq(FinSettlement::getStoreId, store.getId())
                    .eq(FinSettlement::getSettleType, type)
                    .eq(FinSettlement::getPeriod, p)
                    .last("LIMIT 1"));
            boolean isNew = fs == null;
            if (isNew) {
                fs = new FinSettlement();
                fs.setTenantId(TenantContext.getTenantId());
                fs.setStoreId(store.getId());
                fs.setSettleType(type);
                fs.setPeriod(p);
                fs.setCreatedBy(TenantContext.getUserId());
                fs.setCreatedAt(TimeUtils.now());
            }
            fs.setRevenue((BigDecimal) metrics.get("revenue"));
            fs.setOrderCount((Integer) metrics.get("orderCount"));
            fs.setRefundAmount((BigDecimal) metrics.get("refundAmount"));
            fs.setRechargeAmount((BigDecimal) metrics.get("rechargeAmount"));
            fs.setBalanceConsume((BigDecimal) metrics.get("balanceConsume"));
            fs.setCommissionAmount((BigDecimal) metrics.get("commissionAmount"));
            fs.setGoodsCost((BigDecimal) metrics.get("goodsCost"));
            fs.setGrossProfit((BigDecimal) metrics.get("grossProfit"));
            fs.setCashInflow((BigDecimal) metrics.get("cashInflow"));
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("storeId", store.getId());
            snapshot.put("storeName", store.getName());
            snapshot.put("settleType", type);
            snapshot.put("period", p);
            snapshot.put("revenue", metrics.get("revenue"));
            snapshot.put("paidAmount", metrics.get("paidAmount"));
            snapshot.put("orderCount", metrics.get("orderCount"));
            snapshot.put("refundAmount", metrics.get("refundAmount"));
            snapshot.put("rechargeAmount", metrics.get("rechargeAmount"));
            snapshot.put("balanceConsume", metrics.get("balanceConsume"));
            snapshot.put("cashInflow", metrics.get("cashInflow"));
            snapshot.put("commissionAmount", metrics.get("commissionAmount"));
            snapshot.put("goodsCost", metrics.get("goodsCost"));
            snapshot.put("grossProfit", metrics.get("grossProfit"));
            snapshot.put("avgOrderAmount", metrics.get("avgOrderAmount"));
            snapshot.put("generatedAt", TimeUtils.format(TimeUtils.now()));
            fs.setSnapshot(snapshot);
            if (isNew) {
                financeSettlementMapper.insert(fs);
            } else {
                financeSettlementMapper.updateById(fs);
            }
            results.add(fs);
        }
        return results;
    }

    // ======================== 工具 ========================

    private Map<Long, EmpEmployee> employeeMap(Set<Long> ids) {
        Set<Long> clean = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (clean.isEmpty()) {
            return new HashMap<>();
        }
        return employeeMapper.selectBatchIds(clean).stream().collect(Collectors.toMap(EmpEmployee::getId, e -> e));
    }

    private Map<Long, OrdOrder> orderMap(Set<Long> ids) {
        Set<Long> clean = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (clean.isEmpty()) {
            return new HashMap<>();
        }
        return orderMapper.selectBatchIds(clean).stream().collect(Collectors.toMap(OrdOrder::getId, o -> o));
    }

    private static LocalDate parseDate(String value, LocalDate fallback) {
        if (!StringUtils.hasText(value)) {
            return fallback;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new BizException(400, "日期格式应为 yyyy-MM-dd");
        }
    }

    public static OffsetDateTime dayStart(LocalDate date) {
        return date.atStartOfDay(TimeUtils.ZONE).toOffsetDateTime();
    }

    @SuppressWarnings("unused")
    private static LocalTime unused() {
        return LocalTime.MIDNIGHT;
    }
}
