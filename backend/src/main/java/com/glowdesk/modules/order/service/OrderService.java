package com.glowdesk.modules.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.NoGenerator;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.appointment.service.AppointmentService;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.crm.service.CrmService;
import com.glowdesk.modules.employee.entity.EmpCommissionRule;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.mapper.EmpCommissionRuleMapper;
import com.glowdesk.modules.employee.mapper.EmpEmployeeMapper;
import com.glowdesk.modules.finance.entity.FinCommissionRecord;
import com.glowdesk.modules.finance.mapper.FinCommissionRecordMapper;
import com.glowdesk.modules.inventory.entity.InvProduct;
import com.glowdesk.modules.inventory.service.InventoryService;
import com.glowdesk.modules.marketing.entity.MktCouponUser;
import com.glowdesk.modules.marketing.mapper.MktCouponUserMapper;
import com.glowdesk.modules.marketing.service.MarketingService;
import com.glowdesk.modules.member.entity.MemCard;
import com.glowdesk.modules.member.entity.MemCardTransaction;
import com.glowdesk.modules.member.entity.MemLevel;
import com.glowdesk.modules.member.mapper.MemCardMapper;
import com.glowdesk.modules.member.mapper.MemLevelMapper;
import com.glowdesk.modules.member.service.MemberService;
import com.glowdesk.modules.order.dto.OrderPayRequest;
import com.glowdesk.modules.order.dto.OrderSaveRequest;
import com.glowdesk.modules.order.entity.OrdOrder;
import com.glowdesk.modules.order.entity.OrdOrderItem;
import com.glowdesk.modules.order.entity.OrdOrderItemStaff;
import com.glowdesk.modules.order.mapper.OrdOrderItemMapper;
import com.glowdesk.modules.order.mapper.OrdOrderItemStaffMapper;
import com.glowdesk.modules.order.mapper.OrdOrderMapper;
import com.glowdesk.modules.payment.entity.PayRefund;
import com.glowdesk.modules.payment.entity.PayTransaction;
import com.glowdesk.modules.payment.mapper.PayRefundMapper;
import com.glowdesk.modules.payment.mapper.PayTransactionMapper;
import com.glowdesk.modules.service.entity.SvcService;
import com.glowdesk.modules.service.mapper.SvcServiceMapper;
import com.glowdesk.modules.service.service.ServiceCatalogService;
import com.glowdesk.modules.system.service.SystemConfigService;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrdOrderMapper orderMapper;
    private final OrdOrderItemMapper orderItemMapper;
    private final OrdOrderItemStaffMapper itemStaffMapper;
    private final PayTransactionMapper payTxMapper;
    private final PayRefundMapper refundMapper;
    private final SvcServiceMapper svcServiceMapper;
    private final EmpEmployeeMapper employeeMapper;
    private final EmpCommissionRuleMapper commissionRuleMapper;
    private final FinCommissionRecordMapper commissionRecordMapper;
    private final CrmCustomerMapper customerMapper;
    private final MemLevelMapper memLevelMapper;
    private final MemCardMapper cardMapper;
    private final MktCouponUserMapper couponUserMapper;
    private final MemberService memberService;
    private final MarketingService marketingService;
    private final InventoryService inventoryService;
    private final AppointmentService appointmentService;
    private final CrmService crmService;
    private final ServiceCatalogService serviceCatalogService;
    private final SystemConfigService configService;

    private static final Set<String> CHANNELS = Set.of("CASH", "WECHAT", "ALIPAY", "BANK_CARD", "MEMBER_BALANCE", "TIMES_CARD");

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    private Long resolveStore(Long storeId) {
        Long s = storeId != null ? storeId : TenantContext.getStoreId();
        if (s == null) {
            throw new BizException(400, "请选择门店");
        }
        return s;
    }

    private CrmCustomer requireCustomer(Long customerId) {
        CrmCustomer customer = customerId == null ? null : customerMapper.selectById(customerId);
        if (customer == null) {
            throw new BizException(404, "客户不存在");
        }
        return customer;
    }

    // ======================== 创建订单 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(OrderSaveRequest req) {
        Long storeId = resolveStore(req.getStoreId());
        CrmCustomer customer = requireCustomer(req.getCustomerId());
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new BizException(400, "缺少租户上下文");
        }

        // 1. 解析项目与价格
        record Draft(OrderSaveRequest.Item reqItem, String itemType, Long itemId, String itemName, Long categoryId,
                     BigDecimal price, int quantity, BigDecimal amount, List<OrderSaveRequest.Staff> staffs) {
        }
        List<Draft> drafts = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (OrderSaveRequest.Item it : req.getItems()) {
            String type = it.getItemType() == null ? "" : it.getItemType().trim().toUpperCase();
            int qty = it.getQuantity() == null ? 1 : it.getQuantity();
            if (qty <= 0) {
                throw new BizException(400, "数量必须大于 0");
            }
            BigDecimal price;
            String name;
            Long categoryId = null;
            if ("SERVICE".equals(type)) {
                SvcService svc = svcServiceMapper.selectById(it.getItemId());
                if (svc == null) {
                    throw new BizException(404, "服务项目不存在：" + it.getItemId());
                }
                price = serviceCatalogService.resolveStandardPrice(svc.getId(), storeId);
                if (price == null) {
                    price = nz(svc.getStandardPrice());
                }
                name = svc.getName();
                categoryId = svc.getCategoryId();
            } else if ("GOODS".equals(type)) {
                InvProduct prod = inventoryService.requireProduct(it.getItemId());
                price = nz(prod.getRetailPrice());
                name = prod.getName();
                categoryId = prod.getCategoryId();
            } else {
                throw new BizException(400, "不支持的项目类型：" + it.getItemType());
            }
            price = scale(price);
            BigDecimal amount = scale(price.multiply(BigDecimal.valueOf(qty)));
            if (amount.compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(400, "项目金额不能为负");
            }
            totalAmount = totalAmount.add(amount);
            drafts.add(new Draft(it, type, it.getItemId(), name, categoryId, price, qty, amount,
                    it.getStaffs() == null ? List.of() : it.getStaffs()));
        }
        if (drafts.isEmpty()) {
            throw new BizException(400, "请添加订单项目");
        }
        totalAmount = scale(totalAmount);

        // 2. 会员折扣
        MemLevel level = customer.getLevelId() == null ? null : memLevelMapper.selectById(customer.getLevelId());
        BigDecimal memberDiscount = BigDecimal.ZERO.setScale(2);
        if (level != null && level.getDiscount() != null && level.getDiscount().compareTo(new BigDecimal("100")) < 0) {
            BigDecimal rate = level.getDiscount().max(BigDecimal.ZERO);
            memberDiscount = scale(totalAmount.multiply(new BigDecimal("100").subtract(rate)).divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
            if (memberDiscount.compareTo(totalAmount) > 0) {
                memberDiscount = totalAmount;
            }
        }
        BigDecimal afterMember = totalAmount.subtract(memberDiscount);

        // 3. 手动优惠（需改价权限）
        BigDecimal manualDiscount = scale(req.getDiscountAmount());
        if (manualDiscount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(400, "优惠金额不能为负");
        }
        if (manualDiscount.compareTo(BigDecimal.ZERO) > 0) {
            boolean canDiscount = TenantContext.isPlatformAdmin() || TenantContext.hasPermission("order:discount");
            if (!canDiscount) {
                throw BizException.forbidden("当前账号没有改价/优惠权限");
            }
            if (manualDiscount.compareTo(afterMember) > 0) {
                throw new BizException(400, "优惠金额不能超过订单金额");
            }
        }
        BigDecimal afterManual = afterMember.subtract(manualDiscount);

        // 4. 优惠券
        BigDecimal couponAmount = BigDecimal.ZERO.setScale(2);
        if (req.getCouponUserId() != null) {
            MktCouponUser couponUser = couponUserMapper.selectById(req.getCouponUserId());
            if (couponUser == null) {
                throw new BizException(404, "优惠券不存在");
            }
            List<MarketingService.CouponItem> couponItems = drafts.stream()
                    .map(d -> new MarketingService.CouponItem(d.itemType(), d.itemId(), d.categoryId(), d.amount()))
                    .toList();
            couponAmount = scale(marketingService.calcCouponDiscount(couponUser, customer.getId(), storeId, couponItems));
            if (couponAmount.compareTo(afterManual) > 0) {
                throw new BizException(400, "优惠券抵扣金额超过订单可优惠金额");
            }
        }
        BigDecimal afterCoupon = afterManual.subtract(couponAmount);

        // 5. 积分抵扣
        int pointsUsed = req.getPointsUsed() == null ? 0 : req.getPointsUsed();
        BigDecimal pointsDeduct = BigDecimal.ZERO.setScale(2);
        if (pointsUsed < 0) {
            throw new BizException(400, "积分不能为负");
        }
        if (pointsUsed > 0) {
            int customerPoints = customer.getPoints() == null ? 0 : customer.getPoints();
            if (pointsUsed > customerPoints) {
                throw new BizException(400, "客户积分不足，当前积分 " + customerPoints);
            }
            int deductPerYuan = configService.getInt("points.deduct_per_yuan", 100);
            if (deductPerYuan <= 0) {
                deductPerYuan = 100;
            }
            pointsDeduct = BigDecimal.valueOf(pointsUsed)
                    .divide(BigDecimal.valueOf(deductPerYuan), 2, RoundingMode.DOWN);
            if (pointsDeduct.compareTo(afterCoupon) > 0) {
                throw new BizException(400, "积分抵扣金额超过订单剩余应付金额");
            }
        }
        BigDecimal receivable = scale(afterCoupon.subtract(pointsDeduct));
        if (receivable.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(400, "订单应付金额不能为负");
        }

        // 6. 写入订单
        boolean hold = Boolean.TRUE.equals(req.getHold());
        OrdOrder order = new OrdOrder();
        order.setTenantId(tenantId);
        order.setStoreId(storeId);
        order.setOrderNo(NoGenerator.next("OD"));
        order.setCustomerId(customer.getId());
        order.setCustomerName(customer.getName());
        order.setCashierId(TenantContext.getUserId());
        order.setAppointmentId(req.getAppointmentId());
        order.setCouponUserId(req.getCouponUserId());
        order.setTotalAmount(totalAmount);
        order.setDiscountAmount(manualDiscount);
        order.setMemberDiscountAmount(memberDiscount);
        order.setCouponAmount(couponAmount);
        order.setPointsUsed(pointsUsed);
        order.setPointsDeductAmount(pointsDeduct);
        order.setReceivableAmount(receivable);
        order.setPaidAmount(BigDecimal.ZERO.setScale(2));
        order.setRefundedAmount(BigDecimal.ZERO.setScale(2));
        order.setStatus(hold ? "HOLD" : "UNPAID");
        order.setRemark(req.getRemark());
        order.setPriceAdjustReason(manualDiscount.compareTo(BigDecimal.ZERO) > 0 ? req.getPriceAdjustReason() : null);
        order.setPriceAdjustedBy(manualDiscount.compareTo(BigDecimal.ZERO) > 0 ? TenantContext.getUserId() : null);
        orderMapper.insert(order);

        // 7. 写入明细并分摊优惠
        BigDecimal totalDiscount = totalAmount.subtract(receivable);
        BigDecimal allocated = BigDecimal.ZERO;
        Set<Long> empIds = drafts.stream().flatMap(d -> d.staffs().stream()).map(OrderSaveRequest.Staff::getEmployeeId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, EmpEmployee> empMap = empIds.isEmpty() ? Map.of()
                : employeeMapper.selectBatchIds(empIds).stream().collect(Collectors.toMap(EmpEmployee::getId, e -> e));

        for (int i = 0; i < drafts.size(); i++) {
            Draft d = drafts.get(i);
            BigDecimal itemDiscount;
            if (i == drafts.size() - 1) {
                itemDiscount = totalDiscount.subtract(allocated);
            } else if (totalAmount.compareTo(BigDecimal.ZERO) > 0) {
                itemDiscount = totalDiscount.multiply(d.amount()).divide(totalAmount, 2, RoundingMode.HALF_UP);
                if (allocated.add(itemDiscount).compareTo(totalDiscount) > 0) {
                    itemDiscount = totalDiscount.subtract(allocated);
                }
            } else {
                itemDiscount = BigDecimal.ZERO.setScale(2);
            }
            if (itemDiscount.compareTo(BigDecimal.ZERO) < 0) {
                itemDiscount = BigDecimal.ZERO.setScale(2);
            }
            allocated = allocated.add(itemDiscount);
            BigDecimal actual = d.amount().subtract(itemDiscount);

            OrdOrderItem oi = new OrdOrderItem();
            oi.setTenantId(tenantId);
            oi.setOrderId(order.getId());
            oi.setItemType(d.itemType());
            oi.setItemId(d.itemId());
            oi.setItemName(d.itemName());
            oi.setPrice(d.price());
            oi.setQuantity(d.quantity());
            oi.setAmount(d.amount());
            oi.setDiscountAmount(itemDiscount);
            oi.setActualAmount(actual);
            oi.setRefundedAmount(BigDecimal.ZERO.setScale(2));
            oi.setRefundedQuantity(0);
            oi.setCreatedAt(TimeUtils.now());
            orderItemMapper.insert(oi);

            List<OrderSaveRequest.Staff> staffs = d.staffs().stream().filter(s -> s.getEmployeeId() != null).toList();
            if (!staffs.isEmpty()) {
                BigDecimal sumRatio = staffs.stream().map(s -> nz(s.getShareRatio())).reduce(BigDecimal.ZERO, BigDecimal::add);
                if (sumRatio.compareTo(BigDecimal.ZERO) <= 0) {
                    sumRatio = BigDecimal.valueOf(staffs.size());
                }
                for (OrderSaveRequest.Staff s : staffs) {
                    EmpEmployee emp = empMap.get(s.getEmployeeId());
                    if (emp == null) {
                        throw new BizException(404, "员工不存在：" + s.getEmployeeId());
                    }
                    BigDecimal ratio = nz(s.getShareRatio()).divide(sumRatio, 4, RoundingMode.HALF_UP);
                    OrdOrderItemStaff st = new OrdOrderItemStaff();
                    st.setTenantId(tenantId);
                    st.setOrderItemId(oi.getId());
                    st.setEmployeeId(emp.getId());
                    st.setEmployeeName(emp.getName());
                    st.setShareRatio(ratio);
                    st.setActualAmount(scale(actual.multiply(ratio)));
                    itemStaffMapper.insert(st);
                }
            }
        }

        if (order.getAppointmentId() != null) {
            appointmentService.setOrder(order.getAppointmentId(), order.getId());
        }

        // 8. 0 元订单直接完成
        if (!hold && receivable.compareTo(BigDecimal.ZERO) == 0) {
            order.setStatus("PAID");
            order.setPaidAt(TimeUtils.now());
            orderMapper.updateById(order);
            finalizePaid(order);
        }
        return detail(order.getId());
    }

    // ======================== 支付 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> pay(Long orderId, OrderPayRequest req) {
        Long tenantId = TenantContext.getTenantId();
        String idem = StringUtils.hasText(req.getIdempotentKey()) ? req.getIdempotentKey().trim() : null;
        if (idem != null) {
            Long exists = payTxMapper.selectCount(new LambdaQueryWrapper<PayTransaction>()
                    .eq(PayTransaction::getIdempotentKey, idem + ":0"));
            if (exists != null && exists > 0) {
                Map<String, Object> resp = detail(orderId);
                resp.put("duplicated", true);
                return resp;
            }
        }
        OrdOrder order = orderMapper.selectForUpdate(orderId, tenantId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if ("HOLD".equals(order.getStatus())) {
            throw new BizException(400, "挂单状态请先释放后再收款");
        }
        if (!"UNPAID".equals(order.getStatus())) {
            throw new BizException(400, "订单当前状态不可收款：" + order.getStatus());
        }
        List<OrdOrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrdOrderItem>()
                .eq(OrdOrderItem::getOrderId, orderId).orderByAsc(OrdOrderItem::getId));
        Map<Long, OrdOrderItem> itemMap = items.stream().collect(Collectors.toMap(OrdOrderItem::getId, i -> i));
        CrmCustomer customer = requireCustomer(order.getCustomerId());

        BigDecimal remaining = scale(order.getReceivableAmount().subtract(nz(order.getPaidAmount())));
        BigDecimal sumParts = scale(req.getParts().stream().map(p -> nz(p.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add));
        if (sumParts.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "支付金额必须大于 0");
        }
        if (sumParts.compareTo(remaining) > 0) {
            throw new BizException(400, "支付金额合计超过订单剩余应收金额 " + remaining.stripTrailingZeros().toPlainString() + " 元");
        }

        // 先校验所有支付方式
        for (OrderPayRequest.Part p : req.getParts()) {
            String channel = p.getChannel() == null ? "" : p.getChannel().trim().toUpperCase();
            if (!CHANNELS.contains(channel)) {
                throw new BizException(400, "不支持的支付方式：" + p.getChannel());
            }
            BigDecimal amount = scale(p.getAmount());
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(400, "支付金额必须大于 0");
            }
            if ("MEMBER_BALANCE".equals(channel) || "TIMES_CARD".equals(channel)) {
                if (p.getCardId() == null) {
                    throw new BizException(400, "请选择会员卡");
                }
                MemCard card = cardMapper.selectById(p.getCardId());
                if (card == null) {
                    throw new BizException(404, "会员卡不存在");
                }
                if (!customer.getId().equals(card.getCustomerId())) {
                    throw new BizException(400, "会员卡不属于当前客户");
                }
            }
            if ("TIMES_CARD".equals(channel)) {
                if (p.getOrderItemId() == null) {
                    throw new BizException(400, "次卡支付请指定订单项目");
                }
                OrdOrderItem item = itemMap.get(p.getOrderItemId());
                if (item == null || !"SERVICE".equals(item.getItemType())) {
                    throw new BizException(400, "次卡支付仅支持服务项目");
                }
                if (item.getActualAmount() == null || item.getActualAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BizException(400, "该项目无需支付");
                }
                if (scale(p.getAmount()).compareTo(scale(item.getActualAmount())) != 0) {
                    throw new BizException(400, "次卡支付金额必须等于项目实付金额 " + scale(item.getActualAmount()));
                }
                Long used = payTxMapper.selectCount(new LambdaQueryWrapper<PayTransaction>()
                        .eq(PayTransaction::getOrderId, orderId)
                        .eq(PayTransaction::getChannel, "TIMES_CARD")
                        .eq(PayTransaction::getRemark, "item:" + item.getId())
                        .eq(PayTransaction::getDirection, "PAY"));
                if (used != null && used > 0) {
                    throw new BizException(400, "该项目已使用次卡核销");
                }
            }
        }
        // 次卡支付不允许同一项目重复、不允许同一卡同项目超次数由 memberService 校验
        long timesParts = req.getParts().stream().filter(p -> "TIMES_CARD".equalsIgnoreCase(p.getChannel()))
                .map(OrderPayRequest.Part::getOrderItemId).filter(Objects::nonNull).distinct().count();
        long timesDistinct = req.getParts().stream().filter(p -> "TIMES_CARD".equalsIgnoreCase(p.getChannel()))
                .map(OrderPayRequest.Part::getOrderItemId).filter(Objects::nonNull).distinct().count();
        if (timesParts != timesDistinct) {
            throw new BizException(400, "同一订单项目不能重复使用次卡支付");
        }
        Map<Long, Long> timesItemCount = req.getParts().stream().filter(p -> "TIMES_CARD".equalsIgnoreCase(p.getChannel()))
                .collect(Collectors.groupingBy(OrderPayRequest.Part::getOrderItemId, Collectors.counting()));
        if (timesItemCount.values().stream().anyMatch(c -> c > 1)) {
            throw new BizException(400, "同一订单项目不能重复使用次卡支付");
        }

        // 逐笔写支付流水
        int idx = 0;
        for (OrderPayRequest.Part p : req.getParts()) {
            String channel = p.getChannel().trim().toUpperCase();
            BigDecimal amount = scale(p.getAmount());
            String key = idem == null ? null : idem + ":" + idx;
            PayTransaction tx = new PayTransaction();
            tx.setTenantId(tenantId);
            tx.setStoreId(order.getStoreId());
            tx.setOrderId(orderId);
            tx.setPayNo(NoGenerator.next("PAY"));
            tx.setTransactionNo(NoGenerator.next("TN"));
            tx.setDirection("PAY");
            tx.setChannel(channel);
            tx.setAmount(amount);
            tx.setStatus("SUCCESS");
            tx.setIdempotentKey(key);
            tx.setChannelTradeNo(p.getChannelTradeNo());
            tx.setPaidAt(TimeUtils.now());
            tx.setCreatedAt(TimeUtils.now());

            if ("MEMBER_BALANCE".equals(channel)) {
                MemCardTransaction mt = memberService.consumeByBalance(p.getCardId(), amount, orderId,
                        key == null ? null : key + ":mb");
                tx.setCardId(p.getCardId());
                tx.setRelatedTxId(mt.getId());
                tx.setRemark(StringUtils.hasText(p.getRemark()) ? p.getRemark() : "会员余额支付");
            } else if ("TIMES_CARD".equals(channel)) {
                OrdOrderItem item = itemMap.get(p.getOrderItemId());
                MemCardTransaction mt = memberService.consumeByTimes(p.getCardId(), item.getItemId(), orderId,
                        key == null ? null : key + ":tc");
                tx.setCardId(p.getCardId());
                tx.setRelatedTxId(mt.getId());
                tx.setRemark("item:" + item.getId());
            } else {
                tx.setRemark(p.getRemark());
            }
            payTxMapper.insert(tx);
            idx++;
        }

        BigDecimal newPaid = scale(nz(order.getPaidAmount()).add(sumParts));
        order.setPaidAmount(newPaid);
        boolean fullyPaid = newPaid.compareTo(scale(order.getReceivableAmount())) >= 0;
        if (fullyPaid) {
            order.setPaidAt(TimeUtils.now());
            order.setStatus("PAID");
        }
        orderMapper.updateById(order);

        if (fullyPaid) {
            finalizePaid(order);
        }
        Map<String, Object> resp = detail(orderId);
        resp.put("paidNow", sumParts);
        resp.put("fullyPaid", fullyPaid);
        return resp;
    }

    /**
     * 订单收齐款项后的业务副作用：优惠券核销、积分、客户累计消费与升级、库存扣减、提成、预约完成、售后回访
     */
    private void finalizePaid(OrdOrder order) {
        Long tenantId = order.getTenantId();
        Long orderId = order.getId();
        Long customerId = order.getCustomerId();

        if (order.getCouponUserId() != null) {
            marketingService.markCouponUsed(order.getCouponUserId(), orderId);
        }

        // 积分：先扣抵扣积分，再发放消费积分
        int pointsUsed = order.getPointsUsed() == null ? 0 : order.getPointsUsed();
        if (pointsUsed > 0) {
            memberService.changePoints(customerId, -pointsUsed, "CONSUME", orderId, "订单积分抵扣");
        }
        CrmCustomer afterPoints = requireCustomer(customerId);
        MemLevel level = afterPoints.getLevelId() == null ? null : memLevelMapper.selectById(afterPoints.getLevelId());
        BigDecimal pointsRate = level == null || level.getPointsRate() == null ? BigDecimal.ONE : level.getPointsRate();
        int rewardPoints = scale(order.getReceivableAmount()).multiply(pointsRate).setScale(0, RoundingMode.DOWN).intValue();
        if (rewardPoints > 0) {
            memberService.changePoints(customerId, rewardPoints, "CONSUME_REWARD", orderId,
                    "消费赠送积分（1 元 = " + pointsRate.stripTrailingZeros().toPlainString() + " 积分）");
        }

        // 客户累计消费、等级
        CrmCustomer customer = customerMapper.selectForUpdate(customerId, tenantId);
        if (customer != null) {
            customer.setTotalConsumeAmount(scale(nz(customer.getTotalConsumeAmount()).add(scale(order.getReceivableAmount()))));
            customer.setTotalConsumeCount((customer.getTotalConsumeCount() == null ? 0 : customer.getTotalConsumeCount()) + 1);
            customer.setLastConsumeAt(TimeUtils.now());
            MemLevel upgrade = memberService.matchUpgradeLevel(customer.getTotalConsumeAmount());
            MemLevel current = customer.getLevelId() == null ? null : memLevelMapper.selectById(customer.getLevelId());
            if (upgrade != null && (current == null || upgrade.getRank() > current.getRank())) {
                customer.setLevelId(upgrade.getId());
            } else if (customer.getLevelId() == null) {
                MemLevel lowest = memLevelMapper.selectOne(new LambdaQueryWrapper<MemLevel>()
                        .eq(MemLevel::getStatus, 1).orderByAsc(MemLevel::getRank).last("LIMIT 1"));
                if (lowest != null) {
                    customer.setLevelId(lowest.getId());
                }
            }
            customerMapper.updateById(customer);
        }

        // 库存扣减 & 提成
        List<OrdOrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrdOrderItem>()
                .eq(OrdOrderItem::getOrderId, orderId).orderByAsc(OrdOrderItem::getId));
        List<OrdOrderItemStaff> allStaffs = items.isEmpty() ? List.of()
                : itemStaffMapper.selectList(new LambdaQueryWrapper<OrdOrderItemStaff>()
                .in(OrdOrderItemStaff::getOrderItemId, items.stream().map(OrdOrderItem::getId).toList()));
        Map<Long, List<OrdOrderItemStaff>> staffMap = allStaffs.stream().collect(Collectors.groupingBy(OrdOrderItemStaff::getOrderItemId));
        List<EmpCommissionRule> rules = commissionRuleMapper.selectList(new LambdaQueryWrapper<EmpCommissionRule>()
                .eq(EmpCommissionRule::getStatus, 1));
        Long firstStaffEmployeeId = null;

        for (OrdOrderItem item : items) {
            Long categoryId = null;
            if ("GOODS".equals(item.getItemType())) {
                InvProduct prod = inventoryService.requireProduct(item.getItemId());
                categoryId = prod.getCategoryId();
                inventoryService.consume(order.getStoreId(), item.getItemId(), item.getQuantity(), orderId, order.getOrderNo(), "订单消费出库");
            } else {
                SvcService svc = svcServiceMapper.selectById(item.getItemId());
                categoryId = svc == null ? null : svc.getCategoryId();
            }
            List<OrdOrderItemStaff> staffs = staffMap.getOrDefault(item.getId(), List.of());
            for (OrdOrderItemStaff st : staffs) {
                if (firstStaffEmployeeId == null) {
                    firstStaffEmployeeId = st.getEmployeeId();
                }
                EmpCommissionRule rule = pickRule(rules, st.getEmployeeId(), item.getItemType(), item.getItemId(), categoryId);
                if (rule == null) {
                    continue;
                }
                BigDecimal shareRatio = nz(st.getShareRatio());
                BigDecimal base = scale(nz(item.getActualAmount()).multiply(shareRatio));
                BigDecimal rate = nz(rule.getRate());
                BigDecimal fixed = scale(rule.getFixedAmount());
                BigDecimal commission = scale(base.multiply(rate).divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP).add(fixed));
                if (commission.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                FinCommissionRecord rec = new FinCommissionRecord();
                rec.setTenantId(tenantId);
                rec.setStoreId(order.getStoreId());
                rec.setEmployeeId(st.getEmployeeId());
                rec.setOrderId(orderId);
                rec.setOrderItemId(item.getId());
                rec.setRuleId(rule.getId());
                rec.setRuleName(rule.getRuleName());
                rec.setBaseAmount(base);
                rec.setRate(rate);
                rec.setFixedAmount(fixed);
                rec.setCommissionAmount(commission);
                rec.setStatus("PENDING");
                commissionRecordMapper.insert(rec);
            }
        }

        // 预约完成 & 售后回访任务
        if (order.getAppointmentId() != null) {
            appointmentService.completeByOrder(order.getAppointmentId(), orderId);
        }
        Long assignee = firstStaffEmployeeId != null ? firstStaffEmployeeId : (customer == null ? null : customer.getAdvisorId());
        crmService.createAfterServiceTask(customerId, orderId, order.getStoreId(), assignee);
    }

    /**
     * 匹配提成规则：员工专属优先于通用；项目/分类专属优先于 ALL；再按 priority 升序、id 降序
     */
    private EmpCommissionRule pickRule(List<EmpCommissionRule> rules, Long employeeId, String itemType, Long itemId, Long categoryId) {
        EmpCommissionRule best = null;
        int bestScore = -1;
        for (EmpCommissionRule r : rules) {
            if (r.getEmployeeId() != null && !r.getEmployeeId().equals(employeeId)) {
                continue;
            }
            String targetType = r.getTargetType() == null ? "ALL" : r.getTargetType().toUpperCase();
            boolean targetMatch;
            int targetScore;
            switch (targetType) {
                case "ALL" -> {
                    targetMatch = true;
                    targetScore = 0;
                }
                case "SERVICE" -> {
                    targetMatch = "SERVICE".equals(itemType) && Objects.equals(r.getTargetId(), itemId);
                    targetScore = targetMatch ? 2 : -1;
                }
                case "GOODS" -> {
                    targetMatch = "GOODS".equals(itemType) && Objects.equals(r.getTargetId(), itemId);
                    targetScore = targetMatch ? 2 : -1;
                }
                case "CATEGORY" -> {
                    targetMatch = categoryId != null && Objects.equals(r.getTargetId(), categoryId);
                    targetScore = targetMatch ? 1 : -1;
                }
                default -> {
                    targetMatch = false;
                    targetScore = -1;
                }
            }
            if (!targetMatch) {
                continue;
            }
            int score = targetScore + (r.getEmployeeId() != null ? 4 : 0);
            if (best == null || score > bestScore
                    || (score == bestScore && r.getPriority() != null && best.getPriority() != null && r.getPriority() < best.getPriority())
                    || (score == bestScore && (r.getPriority() == null || Objects.equals(r.getPriority(), best.getPriority())) && r.getId() > best.getId())) {
                best = r;
                bestScore = score;
            }
        }
        return best;
    }

    // ======================== 取消/释放 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> releaseHold(Long orderId) {
        OrdOrder order = orderMapper.selectForUpdate(orderId, TenantContext.getTenantId());
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!"HOLD".equals(order.getStatus())) {
            throw new BizException(400, "仅挂单状态可以释放");
        }
        order.setStatus("UNPAID");
        orderMapper.updateById(order);
        return detail(orderId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long orderId) {
        OrdOrder order = orderMapper.selectForUpdate(orderId, TenantContext.getTenantId());
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!Set.of("HOLD", "UNPAID").contains(order.getStatus())) {
            throw new BizException(400, "订单已收款或已取消，不能取消");
        }
        if (nz(order.getPaidAmount()).compareTo(BigDecimal.ZERO) > 0) {
            throw new BizException(400, "订单已有收款记录，请走退款流程");
        }
        order.setStatus("CANCELLED");
        orderMapper.updateById(order);
    }

    // ======================== 查询 ========================

    public PageResult<Map<String, Object>> page(String status, Long storeId, Long customerId, String keyword,
                                                LocalDate dateFrom, LocalDate dateTo, long page, long size) {
        LambdaQueryWrapper<OrdOrder> qw = new LambdaQueryWrapper<OrdOrder>()
                .eq(StringUtils.hasText(status), OrdOrder::getStatus, status)
                .eq(storeId != null, OrdOrder::getStoreId, storeId)
                .eq(customerId != null, OrdOrder::getCustomerId, customerId)
                .and(StringUtils.hasText(keyword), w -> w.like(OrdOrder::getOrderNo, keyword)
                        .or().like(OrdOrder::getCustomerName, keyword))
                .ge(dateFrom != null, OrdOrder::getCreatedAt, dateFrom == null ? null : TimeUtils.startOfDay(dateFrom))
                .lt(dateTo != null, OrdOrder::getCreatedAt, dateTo == null ? null : TimeUtils.endOfDay(dateTo))
                .orderByDesc(OrdOrder::getId);
        Page<OrdOrder> p = orderMapper.selectPage(new Page<>(page, size), qw);
        List<Map<String, Object>> records = new ArrayList<>();
        for (OrdOrder o : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", o.getId());
            m.put("orderNo", o.getOrderNo());
            m.put("storeId", o.getStoreId());
            m.put("customerId", o.getCustomerId());
            m.put("customerName", o.getCustomerName());
            m.put("totalAmount", o.getTotalAmount());
            m.put("discountAmount", o.getDiscountAmount());
            m.put("memberDiscountAmount", o.getMemberDiscountAmount());
            m.put("couponAmount", o.getCouponAmount());
            m.put("pointsDeductAmount", o.getPointsDeductAmount());
            m.put("receivableAmount", o.getReceivableAmount());
            m.put("paidAmount", o.getPaidAmount());
            m.put("refundedAmount", o.getRefundedAmount());
            m.put("status", o.getStatus());
            m.put("remark", o.getRemark());
            m.put("paidAt", o.getPaidAt());
            m.put("createdAt", o.getCreatedAt());
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    public Map<String, Object> detail(Long orderId) {
        OrdOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        List<OrdOrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrdOrderItem>()
                .eq(OrdOrderItem::getOrderId, orderId).orderByAsc(OrdOrderItem::getId));
        Map<Long, List<OrdOrderItemStaff>> staffMap = items.isEmpty() ? Map.of()
                : itemStaffMapper.selectList(new LambdaQueryWrapper<OrdOrderItemStaff>()
                        .in(OrdOrderItemStaff::getOrderItemId, items.stream().map(OrdOrderItem::getId).toList()))
                .stream().collect(Collectors.groupingBy(OrdOrderItemStaff::getOrderItemId));
        List<Map<String, Object>> itemList = new ArrayList<>();
        for (OrdOrderItem it : items) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", it.getId());
            m.put("itemType", it.getItemType());
            m.put("itemId", it.getItemId());
            m.put("itemName", it.getItemName());
            m.put("price", it.getPrice());
            m.put("quantity", it.getQuantity());
            m.put("amount", it.getAmount());
            m.put("discountAmount", it.getDiscountAmount());
            m.put("actualAmount", it.getActualAmount());
            m.put("refundedAmount", it.getRefundedAmount());
            m.put("refundedQuantity", it.getRefundedQuantity());
            m.put("staffs", staffMap.getOrDefault(it.getId(), List.of()));
            itemList.add(m);
        }
        List<PayTransaction> payments = payTxMapper.selectList(new LambdaQueryWrapper<PayTransaction>()
                .eq(PayTransaction::getOrderId, orderId).orderByAsc(PayTransaction::getId));
        List<PayRefund> refunds = refundMapper.selectList(new LambdaQueryWrapper<PayRefund>()
                .eq(PayRefund::getOrderId, orderId).orderByDesc(PayRefund::getId));
        List<FinCommissionRecord> commissions = commissionRecordMapper.selectList(new LambdaQueryWrapper<FinCommissionRecord>()
                .eq(FinCommissionRecord::getOrderId, orderId));
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("order", order);
        resp.put("items", itemList);
        resp.put("payments", payments);
        resp.put("refunds", refunds);
        resp.put("commissions", commissions);
        return resp;
    }
}
