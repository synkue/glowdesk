package com.glowdesk.modules.payment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.NoGenerator;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.finance.entity.FinCommissionAdjust;
import com.glowdesk.modules.finance.entity.FinCommissionRecord;
import com.glowdesk.modules.finance.mapper.FinCommissionAdjustMapper;
import com.glowdesk.modules.finance.mapper.FinCommissionRecordMapper;
import com.glowdesk.modules.inventory.service.InventoryService;
import com.glowdesk.modules.marketing.service.MarketingService;
import com.glowdesk.modules.member.entity.MemPointsLog;
import com.glowdesk.modules.member.mapper.MemPointsLogMapper;
import com.glowdesk.modules.member.service.MemberService;
import com.glowdesk.modules.order.entity.OrdOrder;
import com.glowdesk.modules.order.entity.OrdOrderItem;
import com.glowdesk.modules.order.mapper.OrdOrderItemMapper;
import com.glowdesk.modules.order.mapper.OrdOrderMapper;
import com.glowdesk.modules.payment.dto.RefundApplyRequest;
import com.glowdesk.modules.payment.dto.RefundAuditRequest;
import com.glowdesk.modules.payment.entity.PayRefund;
import com.glowdesk.modules.payment.entity.PayRefundLeg;
import com.glowdesk.modules.payment.entity.PayTransaction;
import com.glowdesk.modules.payment.mapper.PayRefundLegMapper;
import com.glowdesk.modules.payment.mapper.PayRefundMapper;
import com.glowdesk.modules.payment.mapper.PayTransactionMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RefundService {

    private final PayRefundMapper refundMapper;
    private final PayRefundLegMapper refundLegMapper;
    private final PayTransactionMapper payTxMapper;
    private final OrdOrderMapper orderMapper;
    private final OrdOrderItemMapper orderItemMapper;
    private final CrmCustomerMapper customerMapper;
    private final MemPointsLogMapper pointsLogMapper;
    private final FinCommissionRecordMapper commissionRecordMapper;
    private final FinCommissionAdjustMapper commissionAdjustMapper;
    private final MemberService memberService;
    private final MarketingService marketingService;
    private final InventoryService inventoryService;

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    // ======================== 退款申请 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> apply(Long orderId, RefundApplyRequest req) {
        Long tenantId = TenantContext.getTenantId();
        String idem = StringUtils.hasText(req.getIdempotentKey()) ? req.getIdempotentKey().trim() : null;
        if (idem != null) {
            PayRefund existing = refundMapper.selectOne(new LambdaQueryWrapper<PayRefund>()
                    .eq(PayRefund::getIdempotentKey, idem).last("LIMIT 1"));
            if (existing != null) {
                Map<String, Object> resp = detail(existing.getId());
                resp.put("duplicated", true);
                return resp;
            }
        }
        OrdOrder order = orderMapper.selectForUpdate(orderId, tenantId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!"PAID".equals(order.getStatus()) && !"PARTIAL_REFUNDED".equals(order.getStatus())) {
            throw new BizException(400, "订单当前状态不可退款：" + order.getStatus());
        }
        BigDecimal paid = scale(order.getPaidAmount());
        BigDecimal refunded = scale(order.getRefundedAmount());
        BigDecimal remaining = paid.subtract(refunded);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "订单已全额退款");
        }
        List<PayRefund> pendings = refundMapper.selectList(new LambdaQueryWrapper<PayRefund>()
                .eq(PayRefund::getOrderId, orderId).eq(PayRefund::getStatus, "PENDING"));
        BigDecimal pendingSum = pendings.stream().map(r -> nz(r.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal refundable = remaining.subtract(pendingSum);
        if (refundable.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "该订单已有待审核退款，退款金额已达上限");
        }

        String type = req.getRefundType() == null ? "" : req.getRefundType().trim().toUpperCase();
        BigDecimal amount;
        if (req.getAmount() == null) {
            if (StringUtils.hasText(type) && !"FULL".equals(type)) {
                throw new BizException(400, "请输入退款金额");
            }
            amount = refundable;
            type = "FULL";
        } else {
            amount = scale(req.getAmount());
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(400, "退款金额必须大于 0");
            }
            if (amount.compareTo(refundable) > 0) {
                throw new BizException(400, "退款金额不能超过可退金额 " + refundable.stripTrailingZeros().toPlainString() + " 元");
            }
            if (!StringUtils.hasText(type)) {
                type = amount.compareTo(remaining) == 0 ? "FULL" : "PARTIAL";
            }
        }

        PayRefund refund = new PayRefund();
        refund.setTenantId(tenantId);
        refund.setStoreId(order.getStoreId());
        refund.setOrderId(orderId);
        refund.setRefundNo(NoGenerator.next("RF"));
        refund.setAmount(amount);
        refund.setRefundType(type);
        refund.setReason(req.getReason());
        refund.setStatus("PENDING");
        refund.setAppliedBy(TenantContext.getUserId());
        refund.setIdempotentKey(idem);
        refundMapper.insert(refund);
        return detail(refund.getId());
    }

    // ======================== 退款审核并执行 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> audit(Long refundId, RefundAuditRequest req) {
        Long tenantId = TenantContext.getTenantId();
        PayRefund refund = refundMapper.selectById(refundId);
        if (refund == null) {
            throw new BizException(404, "退款申请不存在");
        }
        if (!"PENDING".equals(refund.getStatus())) {
            throw new BizException(400, "退款申请已处理：" + refund.getStatus());
        }
        if (!Boolean.TRUE.equals(req.getApprove())) {
            refund.setStatus("REJECTED");
            refund.setAuditedBy(TenantContext.getUserId());
            refund.setAuditRemark(req.getAuditRemark());
            refund.setAuditedAt(TimeUtils.now());
            refundMapper.updateById(refund);
            return detail(refundId);
        }
        OrdOrder order = orderMapper.selectForUpdate(refund.getOrderId(), tenantId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!"PAID".equals(order.getStatus()) && !"PARTIAL_REFUNDED".equals(order.getStatus())) {
            throw new BizException(400, "订单当前状态不可退款：" + order.getStatus());
        }
        BigDecimal paid = scale(order.getPaidAmount());
        BigDecimal refundedBefore = scale(order.getRefundedAmount());
        BigDecimal amount = scale(refund.getAmount());
        if (refundedBefore.add(amount).compareTo(paid) > 0) {
            throw new BizException(400, "退款金额超过订单可退金额");
        }

        // 1. 原路退回：按原支付流水分摊
        List<PayTransaction> originTxs = payTxMapper.selectList(new LambdaQueryWrapper<PayTransaction>()
                .eq(PayTransaction::getOrderId, order.getId())
                .eq(PayTransaction::getDirection, "PAY")
                .orderByAsc(PayTransaction::getId));
        BigDecimal remainingToRefund = amount;
        for (PayTransaction orig : originTxs) {
            if (remainingToRefund.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            if ("TIMES_CARD".equals(orig.getChannel())) {
                continue;
            }
            BigDecimal already = refundLegMapper.selectList(new LambdaQueryWrapper<PayRefundLeg>()
                            .eq(PayRefundLeg::getOriginalTransactionId, orig.getId()))
                    .stream().map(l -> nz(l.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal available = nz(orig.getAmount()).subtract(already);
            if (available.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal legAmount = available.min(remainingToRefund);
            String key = "rf:" + refundId + ":tx:" + orig.getId();

            PayTransaction refundTx = new PayTransaction();
            refundTx.setTenantId(tenantId);
            refundTx.setStoreId(order.getStoreId());
            refundTx.setOrderId(order.getId());
            refundTx.setPayNo(NoGenerator.next("PAY"));
            refundTx.setTransactionNo(NoGenerator.next("TN"));
            refundTx.setDirection("REFUND");
            refundTx.setChannel(orig.getChannel());
            refundTx.setAmount(legAmount);
            refundTx.setStatus("SUCCESS");
            refundTx.setCardId(orig.getCardId());
            refundTx.setRelatedTxId(orig.getId());
            refundTx.setRefundId(refund.getId());
            refundTx.setRemark("退款：" + refund.getRefundNo());
            refundTx.setPaidAt(TimeUtils.now());
            refundTx.setCreatedAt(TimeUtils.now());
            payTxMapper.insert(refundTx);

            PayRefundLeg leg = new PayRefundLeg();
            leg.setTenantId(tenantId);
            leg.setRefundId(refund.getId());
            leg.setOriginalTransactionId(orig.getId());
            leg.setRefundTransactionId(refundTx.getId());
            leg.setChannel(orig.getChannel());
            leg.setAmount(legAmount);
            leg.setCardId(orig.getCardId());
            leg.setRestoredPoints(0);
            leg.setRemark("原路退回");
            leg.setCreatedAt(TimeUtils.now());

            if ("MEMBER_BALANCE".equals(orig.getChannel())) {
                memberService.refundBalanceConsume(orig.getRelatedTxId(), legAmount, order.getId(), key + ":mb", "订单退款退回余额");
                leg.setRemark("退回会员卡余额");
            }
            refundLegMapper.insert(leg);
            remainingToRefund = remainingToRefund.subtract(legAmount);
        }
        // 次卡核销部分：仅整笔退回次数
        if (remainingToRefund.compareTo(BigDecimal.ZERO) > 0) {
            for (PayTransaction orig : originTxs) {
                if (remainingToRefund.compareTo(BigDecimal.ZERO) <= 0) {
                    break;
                }
                if (!"TIMES_CARD".equals(orig.getChannel())) {
                    continue;
                }
                BigDecimal already = refundLegMapper.selectList(new LambdaQueryWrapper<PayRefundLeg>()
                                .eq(PayRefundLeg::getOriginalTransactionId, orig.getId()))
                        .stream().map(l -> nz(l.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
                if (already.compareTo(BigDecimal.ZERO) > 0) {
                    continue;
                }
                if (remainingToRefund.compareTo(nz(orig.getAmount())) < 0) {
                    throw new BizException(400, "次卡核销部分不支持按比例部分退款，请整单退款或调整退款金额");
                }
                String key = "rf:" + refundId + ":tx:" + orig.getId();
                memberService.refundTimesConsume(orig.getRelatedTxId(), order.getId(), key + ":tc", "订单退款返还次数");

                PayTransaction refundTx = new PayTransaction();
                refundTx.setTenantId(tenantId);
                refundTx.setStoreId(order.getStoreId());
                refundTx.setOrderId(order.getId());
                refundTx.setPayNo(NoGenerator.next("PAY"));
                refundTx.setTransactionNo(NoGenerator.next("TN"));
                refundTx.setDirection("REFUND");
                refundTx.setChannel("TIMES_CARD");
                refundTx.setAmount(orig.getAmount());
                refundTx.setStatus("SUCCESS");
                refundTx.setCardId(orig.getCardId());
                refundTx.setRelatedTxId(orig.getRelatedTxId());
                refundTx.setRefundId(refund.getId());
                refundTx.setRemark("退款返还次数：" + refund.getRefundNo());
                refundTx.setPaidAt(TimeUtils.now());
                refundTx.setCreatedAt(TimeUtils.now());
                payTxMapper.insert(refundTx);

                PayRefundLeg leg = new PayRefundLeg();
                leg.setTenantId(tenantId);
                leg.setRefundId(refund.getId());
                leg.setOriginalTransactionId(orig.getId());
                leg.setRefundTransactionId(refundTx.getId());
                leg.setChannel("TIMES_CARD");
                leg.setAmount(orig.getAmount());
                leg.setCardId(orig.getCardId());
                leg.setRestoredPoints(0);
                leg.setRemark("返还次卡次数");
                leg.setCreatedAt(TimeUtils.now());
                refundLegMapper.insert(leg);
                remainingToRefund = remainingToRefund.subtract(nz(orig.getAmount()));
            }
        }
        if (remainingToRefund.compareTo(BigDecimal.ZERO) > 0) {
            throw new BizException(400, "退款金额分摊失败，请检查订单支付记录");
        }

        // 2. 订单明细退款金额与库存退回
        BigDecimal newRefundedTotal = refundedBefore.add(amount);
        boolean fullyRefunded = newRefundedTotal.compareTo(paid) >= 0;
        BigDecimal ratioCumulative = fullyRefunded ? BigDecimal.ONE
                : newRefundedTotal.divide(paid, 6, RoundingMode.HALF_UP);
        List<OrdOrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrdOrderItem>()
                .eq(OrdOrderItem::getOrderId, order.getId()).orderByAsc(OrdOrderItem::getId));
        for (OrdOrderItem item : items) {
            BigDecimal actual = scale(item.getActualAmount());
            BigDecimal oldRefunded = scale(item.getRefundedAmount());
            BigDecimal newRefunded = fullyRefunded ? actual
                    : actual.multiply(ratioCumulative).setScale(2, RoundingMode.HALF_UP);
            if (newRefunded.compareTo(actual) > 0) {
                newRefunded = actual;
            }
            if (newRefunded.compareTo(oldRefunded) < 0) {
                newRefunded = oldRefunded;
            }
            item.setRefundedAmount(newRefunded);
            if ("GOODS".equals(item.getItemType()) && item.getQuantity() != null && item.getQuantity() > 0) {
                int alreadyQty = item.getRefundedQuantity() == null ? 0 : item.getRefundedQuantity();
                int targetQty = fullyRefunded ? item.getQuantity()
                        : BigDecimal.valueOf(item.getQuantity()).multiply(ratioCumulative).setScale(0, RoundingMode.DOWN).intValue();
                if (targetQty > item.getQuantity()) {
                    targetQty = item.getQuantity();
                }
                int returnQty = targetQty - alreadyQty;
                if (returnQty > 0) {
                    inventoryService.returnGoods(order.getStoreId(), item.getItemId(), returnQty, order.getId(), order.getOrderNo(), "订单退款退回库存");
                    item.setRefundedQuantity(alreadyQty + returnQty);
                }
            }
            orderItemMapper.updateById(item);
        }

        // 3. 更新订单状态
        order.setRefundedAmount(newRefundedTotal);
        order.setStatus(fullyRefunded ? "REFUNDED" : "PARTIAL_REFUNDED");
        orderMapper.updateById(order);

        // 4. 客户累计消费
        CrmCustomer customer = customerMapper.selectForUpdate(order.getCustomerId(), tenantId);
        if (customer != null) {
            BigDecimal total = scale(nz(customer.getTotalConsumeAmount()).subtract(amount));
            if (total.compareTo(BigDecimal.ZERO) < 0) {
                total = BigDecimal.ZERO.setScale(2);
            }
            customer.setTotalConsumeAmount(total);
            if (fullyRefunded) {
                int cnt = customer.getTotalConsumeCount() == null ? 0 : customer.getTotalConsumeCount();
                customer.setTotalConsumeCount(Math.max(0, cnt - 1));
            }
            customerMapper.updateById(customer);
        }

        // 5. 积分回退/追回
        int pointsUsed = order.getPointsUsed() == null ? 0 : order.getPointsUsed();
        if (pointsUsed > 0) {
            int target = fullyRefunded ? pointsUsed
                    : BigDecimal.valueOf(pointsUsed).multiply(ratioCumulative).setScale(0, RoundingMode.DOWN).intValue();
            int alreadyRestored = pointsLogMapper.selectList(new LambdaQueryWrapper<MemPointsLog>()
                            .eq(MemPointsLog::getOrderId, order.getId()).eq(MemPointsLog::getBizType, "REFUND_RESTORE"))
                    .stream().mapToInt(l -> l.getChangeAmount() == null ? 0 : l.getChangeAmount()).sum();
            int delta = target - alreadyRestored;
            if (delta > 0) {
                memberService.changePoints(order.getCustomerId(), delta, "REFUND_RESTORE", order.getId(), "订单退款返还抵扣积分");
            }
        }
        List<MemPointsLog> rewardLogs = pointsLogMapper.selectList(new LambdaQueryWrapper<MemPointsLog>()
                .eq(MemPointsLog::getOrderId, order.getId()).eq(MemPointsLog::getBizType, "CONSUME_REWARD"));
        int rewardTotal = rewardLogs.stream().mapToInt(l -> l.getChangeAmount() == null ? 0 : l.getChangeAmount()).sum();
        if (rewardTotal > 0) {
            int target = fullyRefunded ? rewardTotal
                    : BigDecimal.valueOf(rewardTotal).multiply(ratioCumulative).setScale(0, RoundingMode.DOWN).intValue();
            int alreadyDeducted = pointsLogMapper.selectList(new LambdaQueryWrapper<MemPointsLog>()
                            .eq(MemPointsLog::getOrderId, order.getId()).eq(MemPointsLog::getBizType, "REFUND_DEDUCT"))
                    .stream().mapToInt(l -> Math.abs(l.getChangeAmount() == null ? 0 : l.getChangeAmount())).sum();
            int delta = target - alreadyDeducted;
            if (delta > 0) {
                CrmCustomer cur = customerMapper.selectById(order.getCustomerId());
                int available = cur == null || cur.getPoints() == null ? 0 : cur.getPoints();
                int deduct = Math.min(delta, available);
                if (deduct > 0) {
                    memberService.changePoints(order.getCustomerId(), -deduct, "REFUND_DEDUCT", order.getId(), "订单退款追回赠送积分");
                }
            }
        }

        // 6. 全额退款恢复优惠券
        if (fullyRefunded && order.getCouponUserId() != null) {
            marketingService.restoreCoupon(order.getCouponUserId());
        }

        // 7. 提成冲回
        List<FinCommissionRecord> records = commissionRecordMapper.selectList(new LambdaQueryWrapper<FinCommissionRecord>()
                .eq(FinCommissionRecord::getOrderId, order.getId()));
        for (FinCommissionRecord rec : records) {
            BigDecimal total = nz(rec.getCommissionAmount());
            if (total.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal target = fullyRefunded ? total
                    : total.multiply(ratioCumulative).setScale(2, RoundingMode.HALF_UP);
            BigDecimal alreadyReversed = commissionAdjustMapper.selectList(new LambdaQueryWrapper<FinCommissionAdjust>()
                            .eq(FinCommissionAdjust::getCommissionRecordId, rec.getId())
                            .eq(FinCommissionAdjust::getAdjustType, "REFUND_REVERSAL"))
                    .stream().map(a -> nz(a.getAmount()).abs()).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal delta = target.subtract(alreadyReversed);
            if (delta.compareTo(new BigDecimal("0.005")) > 0) {
                FinCommissionAdjust adj = new FinCommissionAdjust();
                adj.setTenantId(tenantId);
                adj.setStoreId(order.getStoreId());
                adj.setEmployeeId(rec.getEmployeeId());
                adj.setOrderId(order.getId());
                adj.setCommissionRecordId(rec.getId());
                adj.setAdjustType("REFUND_REVERSAL");
                adj.setAmount(delta.negate());
                adj.setReason("订单退款冲回提成：" + refund.getRefundNo());
                adj.setSettlementId(null);
                adj.setCreatedBy(TenantContext.getUserId());
                adj.setCreatedAt(TimeUtils.now());
                commissionAdjustMapper.insert(adj);
            }
        }

        // 8. 更新退款单
        refund.setStatus("SUCCESS");
        refund.setAuditedBy(TenantContext.getUserId());
        refund.setAuditRemark(req.getAuditRemark());
        refund.setAuditedAt(TimeUtils.now());
        refund.setProcessedAt(TimeUtils.now());
        refundMapper.updateById(refund);
        return detail(refundId);
    }

    // ======================== 查询 ========================

    public PageResult<Map<String, Object>> page(String status, Long orderId, String keyword,
                                                LocalDate dateFrom, LocalDate dateTo, long page, long size) {
        LambdaQueryWrapper<PayRefund> qw = new LambdaQueryWrapper<PayRefund>()
                .eq(StringUtils.hasText(status), PayRefund::getStatus, status)
                .eq(orderId != null, PayRefund::getOrderId, orderId)
                .like(StringUtils.hasText(keyword), PayRefund::getRefundNo, keyword)
                .ge(dateFrom != null, PayRefund::getCreatedAt, dateFrom == null ? null : TimeUtils.startOfDay(dateFrom))
                .lt(dateTo != null, PayRefund::getCreatedAt, dateTo == null ? null : TimeUtils.endOfDay(dateTo))
                .orderByDesc(PayRefund::getId);
        Page<PayRefund> p = refundMapper.selectPage(new Page<>(page, size), qw);
        List<Map<String, Object>> records = new ArrayList<>();
        for (PayRefund r : p.getRecords()) {
            OrdOrder order = orderMapper.selectById(r.getOrderId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("refundNo", r.getRefundNo());
            m.put("orderId", r.getOrderId());
            m.put("orderNo", order == null ? null : order.getOrderNo());
            m.put("customerName", order == null ? null : order.getCustomerName());
            m.put("storeId", r.getStoreId());
            m.put("amount", r.getAmount());
            m.put("refundType", r.getRefundType());
            m.put("reason", r.getReason());
            m.put("status", r.getStatus());
            m.put("appliedBy", r.getAppliedBy());
            m.put("auditedBy", r.getAuditedBy());
            m.put("auditRemark", r.getAuditRemark());
            m.put("auditedAt", r.getAuditedAt());
            m.put("processedAt", r.getProcessedAt());
            m.put("createdAt", r.getCreatedAt());
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    public Map<String, Object> detail(Long refundId) {
        PayRefund refund = refundMapper.selectById(refundId);
        if (refund == null) {
            throw new BizException(404, "退款申请不存在");
        }
        OrdOrder order = orderMapper.selectById(refund.getOrderId());
        List<PayRefundLeg> legs = refundLegMapper.selectList(new LambdaQueryWrapper<PayRefundLeg>()
                .eq(PayRefundLeg::getRefundId, refundId).orderByAsc(PayRefundLeg::getId));
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("refund", refund);
        resp.put("order", order);
        resp.put("legs", legs);
        return resp;
    }
}
