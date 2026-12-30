package com.glowdesk.modules.marketing.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.NoGenerator;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.marketing.dto.ActivitySaveRequest;
import com.glowdesk.modules.marketing.dto.CouponSaveRequest;
import com.glowdesk.modules.marketing.entity.MktActivity;
import com.glowdesk.modules.marketing.entity.MktActivityRecord;
import com.glowdesk.modules.marketing.entity.MktCoupon;
import com.glowdesk.modules.marketing.entity.MktCouponUser;
import com.glowdesk.modules.marketing.mapper.MktActivityMapper;
import com.glowdesk.modules.marketing.mapper.MktActivityRecordMapper;
import com.glowdesk.modules.marketing.mapper.MktCouponMapper;
import com.glowdesk.modules.marketing.mapper.MktCouponUserMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MarketingService {

    private final MktCouponMapper couponMapper;
    private final MktCouponUserMapper couponUserMapper;
    private final MktActivityMapper activityMapper;
    private final MktActivityRecordMapper activityRecordMapper;
    private final CrmCustomerMapper customerMapper;

    public record CouponItem(String itemType, Long itemId, Long categoryId, BigDecimal amount) {
    }

    public record RechargeGift(BigDecimal gift, Long activityId, String description) {
    }

    // ==================== 优惠券 ====================

    public PageResult<Map<String, Object>> couponPage(String keyword, String couponType, Integer status, long page, long size) {
        LambdaQueryWrapper<MktCoupon> wrapper = new LambdaQueryWrapper<MktCoupon>()
                .like(StringUtils.hasText(keyword), MktCoupon::getName, keyword)
                .eq(StringUtils.hasText(couponType), MktCoupon::getCouponType, couponType)
                .eq(status != null, MktCoupon::getStatus, status)
                .orderByDesc(MktCoupon::getCreatedAt);
        Page<MktCoupon> result = couponMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return new PageResult<>(result.getRecords().stream().map(this::couponVO).toList(),
                result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    private Map<String, Object> couponVO(MktCoupon c) {
        Map<String, Object> m = new LinkedHashMap<>();
        OffsetDateTime now = TimeUtils.now();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("couponType", c.getCouponType());
        m.put("thresholdAmount", c.getThresholdAmount());
        m.put("reduceAmount", c.getReduceAmount());
        m.put("discountRate", c.getDiscountRate());
        m.put("maxDiscount", c.getMaxDiscount());
        m.put("scope", c.getScope());
        m.put("scopeIds", c.getScopeIds());
        m.put("totalCount", c.getTotalCount());
        m.put("issuedCount", c.getIssuedCount());
        m.put("usedCount", c.getUsedCount());
        m.put("perUserLimit", c.getPerUserLimit());
        m.put("validFrom", c.getValidFrom());
        m.put("validTo", c.getValidTo());
        m.put("applicableStores", c.getApplicableStores());
        m.put("applicableCustomer", c.getApplicableCustomer());
        m.put("stackable", c.getStackable());
        m.put("status", c.getStatus());
        m.put("description", c.getDescription());
        m.put("expired", c.getValidTo() != null && c.getValidTo().isBefore(now));
        m.put("createdAt", c.getCreatedAt());
        return m;
    }

    @Transactional
    public MktCoupon saveCoupon(Long id, CouponSaveRequest req) {
        if (!List.of("FULL_REDUCTION", "DISCOUNT", "CASH").contains(req.getCouponType())) {
            throw BizException.badRequest("优惠券类型不正确");
        }
        if (req.getValidTo().isBefore(req.getValidFrom())) {
            throw BizException.badRequest("失效时间必须晚于生效时间");
        }
        if (!List.of("ALL", "SERVICE", "GOODS", "CATEGORY").contains(req.getScope())) {
            throw BizException.badRequest("使用范围不正确");
        }
        if (!List.of("ALL", "NEW", "MEMBER", "BIRTHDAY").contains(req.getApplicableCustomer())) {
            throw BizException.badRequest("适用客户类型不正确");
        }
        if ("FULL_REDUCTION".equals(req.getCouponType()) && req.getReduceAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw BizException.badRequest("满减券的优惠金额必须大于 0");
        }
        if ("DISCOUNT".equals(req.getCouponType()) && req.getDiscountRate().compareTo(new BigDecimal("99")) > 0) {
            throw BizException.badRequest("折扣券折扣比例需小于 100");
        }
        if ("CASH".equals(req.getCouponType()) && req.getReduceAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw BizException.badRequest("代金券的优惠金额必须大于 0");
        }
        if (id == null) {
            MktCoupon coupon = new MktCoupon();
            coupon.setTenantId(TenantContext.getTenantId());
            applyCoupon(coupon, req);
            coupon.setIssuedCount(0);
            coupon.setUsedCount(0);
            couponMapper.insert(coupon);
            return coupon;
        }
        MktCoupon coupon = couponMapper.selectById(id);
        if (coupon == null) {
            throw BizException.notFound("优惠券不存在");
        }
        if (req.getTotalCount() < coupon.getIssuedCount()) {
            throw BizException.badRequest("发放总量不能小于已发放数量 " + coupon.getIssuedCount());
        }
        applyCoupon(coupon, req);
        couponMapper.updateById(coupon);
        return coupon;
    }

    private void applyCoupon(MktCoupon coupon, CouponSaveRequest req) {
        coupon.setName(req.getName().trim());
        coupon.setCouponType(req.getCouponType());
        coupon.setThresholdAmount(req.getThresholdAmount() == null ? BigDecimal.ZERO : req.getThresholdAmount());
        coupon.setReduceAmount(req.getReduceAmount() == null ? BigDecimal.ZERO : req.getReduceAmount());
        coupon.setDiscountRate(req.getDiscountRate() == null ? new BigDecimal("100") : req.getDiscountRate());
        coupon.setMaxDiscount(req.getMaxDiscount());
        coupon.setScope(req.getScope());
        coupon.setScopeIds(req.getScopeIds());
        coupon.setTotalCount(req.getTotalCount());
        coupon.setPerUserLimit(req.getPerUserLimit() == null ? 1 : req.getPerUserLimit());
        coupon.setValidFrom(req.getValidFrom());
        coupon.setValidTo(req.getValidTo());
        coupon.setApplicableStores(req.getApplicableStores());
        coupon.setApplicableCustomer(req.getApplicableCustomer());
        coupon.setStackable(Boolean.TRUE.equals(req.getStackable()));
        coupon.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        coupon.setDescription(req.getDescription());
    }

    @Transactional
    public void deleteCoupon(Long id) {
        if (couponMapper.selectById(id) == null) {
            throw BizException.notFound("优惠券不存在");
        }
        Long used = couponUserMapper.selectCount(new LambdaQueryWrapper<MktCouponUser>()
                .eq(MktCouponUser::getCouponId, id).eq(MktCouponUser::getStatus, "USED"));
        if (used != null && used > 0) {
            throw BizException.badRequest("该优惠券已被使用，不能删除，可将其停用");
        }
        couponMapper.deleteById(id);
    }

    @Transactional
    public Map<String, Object> issueCoupon(Long couponId, List<Long> customerIds) {
        MktCoupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || coupon.getStatus() == null || coupon.getStatus() != 1) {
            throw BizException.badRequest("优惠券不存在或已停用");
        }
        OffsetDateTime now = TimeUtils.now();
        if (now.isBefore(coupon.getValidFrom()) || now.isAfter(coupon.getValidTo())) {
            throw BizException.badRequest("优惠券不在可发放的有效期内");
        }
        int issued = 0;
        List<String> skipped = new ArrayList<>();
        for (Long customerId : customerIds.stream().distinct().toList()) {
            CrmCustomer customer = customerMapper.selectById(customerId);
            if (customer == null) {
                skipped.add("客户#" + customerId + "不存在");
                continue;
            }
            if (coupon.getIssuedCount() >= coupon.getTotalCount()) {
                throw BizException.badRequest("优惠券发放总量已领完");
            }
            long owned = couponUserMapper.selectCount(new LambdaQueryWrapper<MktCouponUser>()
                    .eq(MktCouponUser::getCouponId, couponId).eq(MktCouponUser::getCustomerId, customerId));
            if (owned >= coupon.getPerUserLimit()) {
                skipped.add(customer.getName() + "已达每人限领上限");
                continue;
            }
            if (!matchesCustomer(coupon, customer, now)) {
                skipped.add(customer.getName() + "不符合适用客户条件");
                continue;
            }
            MktCouponUser cu = new MktCouponUser();
            cu.setTenantId(TenantContext.getTenantId());
            cu.setCustomerId(customerId);
            cu.setCouponId(couponId);
            cu.setCouponCode(NoGenerator.code(10));
            cu.setStatus("UNUSED");
            cu.setReceivedAt(now);
            cu.setExpireAt(coupon.getValidTo());
            couponUserMapper.insert(cu);
            issued++;
        }
        coupon.setIssuedCount(coupon.getIssuedCount() + issued);
        couponMapper.updateById(coupon);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("issued", issued);
        result.put("skipped", skipped);
        return result;
    }

    private boolean matchesCustomer(MktCoupon coupon, CrmCustomer customer, OffsetDateTime now) {
        String type = coupon.getApplicableCustomer();
        if (type == null || "ALL".equals(type)) {
            return true;
        }
        return switch (type) {
            case "NEW" -> customer.getTotalConsumeCount() == null || customer.getTotalConsumeCount() == 0;
            case "BIRTHDAY" -> customer.getBirthday() != null
                    && customer.getBirthday().getMonthValue() == now.atZoneSameInstant(TimeUtils.ZONE).getMonthValue();
            case "MEMBER" -> customer.getTotalConsumeCount() != null && customer.getTotalConsumeCount() > 0;
            default -> true;
        };
    }

    public PageResult<Map<String, Object>> couponUserPage(Long customerId, String status, String keyword, long page, long size) {
        LambdaQueryWrapper<MktCouponUser> wrapper = new LambdaQueryWrapper<MktCouponUser>()
                .eq(customerId != null, MktCouponUser::getCustomerId, customerId)
                .eq(StringUtils.hasText(status), MktCouponUser::getStatus, status);
        if (StringUtils.hasText(keyword)) {
            List<Long> customerIds = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                            .like(CrmCustomer::getName, keyword).or().like(CrmCustomer::getPhone, keyword))
                    .stream().map(CrmCustomer::getId).toList();
            if (customerIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, page, size, 0);
            }
            wrapper.in(MktCouponUser::getCustomerId, customerIds);
        }
        wrapper.orderByDesc(MktCouponUser::getReceivedAt);
        Page<MktCouponUser> result = couponUserMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return new PageResult<>(enrichCouponUsers(result.getRecords()), result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    public List<Map<String, Object>> availableCoupons(Long customerId) {
        OffsetDateTime now = TimeUtils.now();
        List<MktCouponUser> cards = couponUserMapper.selectList(new LambdaQueryWrapper<MktCouponUser>()
                .eq(MktCouponUser::getCustomerId, customerId).eq(MktCouponUser::getStatus, "UNUSED")
                .gt(MktCouponUser::getExpireAt, now));
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> m : enrichCouponUsers(cards)) {
            if (Boolean.TRUE.equals(m.get("couponActive"))) {
                list.add(m);
            }
        }
        return list;
    }

    private List<Map<String, Object>> enrichCouponUsers(List<MktCouponUser> users) {
        if (users.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> couponIds = users.stream().map(MktCouponUser::getCouponId).collect(Collectors.toSet());
        Set<Long> customerIds = users.stream().map(MktCouponUser::getCustomerId).collect(Collectors.toSet());
        Map<Long, MktCoupon> coupons = couponMapper.selectBatchIds(couponIds).stream().collect(Collectors.toMap(MktCoupon::getId, c -> c));
        Map<Long, CrmCustomer> customers = customerMapper.selectBatchIds(customerIds).stream().collect(Collectors.toMap(CrmCustomer::getId, c -> c));
        OffsetDateTime now = TimeUtils.now();
        List<Map<String, Object>> list = new ArrayList<>();
        for (MktCouponUser u : users) {
            MktCoupon c = coupons.get(u.getCouponId());
            CrmCustomer customer = customers.get(u.getCustomerId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("couponId", u.getCouponId());
            m.put("couponName", c == null ? null : c.getName());
            m.put("couponType", c == null ? null : c.getCouponType());
            m.put("thresholdAmount", c == null ? null : c.getThresholdAmount());
            m.put("reduceAmount", c == null ? null : c.getReduceAmount());
            m.put("discountRate", c == null ? null : c.getDiscountRate());
            m.put("maxDiscount", c == null ? null : c.getMaxDiscount());
            m.put("scope", c == null ? null : c.getScope());
            m.put("scopeIds", c == null ? null : c.getScopeIds());
            m.put("applicableStores", c == null ? null : c.getApplicableStores());
            m.put("couponActive", c != null && c.getStatus() != null && c.getStatus() == 1);
            m.put("customerId", u.getCustomerId());
            m.put("customerName", customer == null ? null : customer.getName());
            m.put("couponCode", u.getCouponCode());
            m.put("status", u.getStatus());
            m.put("receivedAt", u.getReceivedAt());
            m.put("expireAt", u.getExpireAt());
            m.put("usedAt", u.getUsedAt());
            m.put("orderId", u.getOrderId());
            m.put("expired", u.getExpireAt() != null && u.getExpireAt().isBefore(now));
            list.add(m);
        }
        return list;
    }

    /**
     * 结算时校验并计算优惠券优惠金额（不修改数据）
     */
    public BigDecimal calcCouponDiscount(MktCouponUser couponUser, Long customerId, Long storeId, List<CouponItem> items) {
        if (couponUser == null || !couponUser.getCustomerId().equals(customerId)) {
            throw BizException.badRequest("优惠券不属于当前客户");
        }
        if (!"UNUSED".equals(couponUser.getStatus())) {
            throw BizException.badRequest("优惠券已使用或已失效");
        }
        if (couponUser.getExpireAt() != null && couponUser.getExpireAt().isBefore(TimeUtils.now())) {
            throw BizException.badRequest("优惠券已过期");
        }
        MktCoupon coupon = couponMapper.selectById(couponUser.getCouponId());
        if (coupon == null || coupon.getStatus() == null || coupon.getStatus() != 1) {
            throw BizException.badRequest("优惠券已停用");
        }
        if (coupon.getApplicableStores() != null && !coupon.getApplicableStores().isEmpty()
                && storeId != null && !coupon.getApplicableStores().contains(storeId)) {
            throw BizException.badRequest("该优惠券不适用于当前门店");
        }
        BigDecimal eligible = BigDecimal.ZERO;
        for (CouponItem item : items) {
            if (matchesScope(coupon, item)) {
                eligible = eligible.add(item.amount());
            }
        }
        if (eligible.compareTo(BigDecimal.ZERO) <= 0) {
            throw BizException.badRequest("订单中没有符合该优惠券使用范围的商品或服务");
        }
        if (coupon.getThresholdAmount() != null && eligible.compareTo(coupon.getThresholdAmount()) < 0) {
            throw BizException.badRequest("未达到优惠券使用门槛（满 " + coupon.getThresholdAmount().stripTrailingZeros().toPlainString() + " 元可用）");
        }
        BigDecimal discount;
        switch (coupon.getCouponType()) {
            case "DISCOUNT" -> {
                BigDecimal rate = coupon.getDiscountRate() == null ? new BigDecimal("100") : coupon.getDiscountRate();
                discount = eligible.multiply(new BigDecimal("100").subtract(rate)).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                if (coupon.getMaxDiscount() != null && coupon.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0
                        && discount.compareTo(coupon.getMaxDiscount()) > 0) {
                    discount = coupon.getMaxDiscount();
                }
            }
            default -> discount = coupon.getReduceAmount() == null ? BigDecimal.ZERO : coupon.getReduceAmount();
        }
        if (discount.compareTo(eligible) > 0) {
            discount = eligible;
        }
        return discount.setScale(2, RoundingMode.HALF_UP);
    }

    private boolean matchesScope(MktCoupon coupon, CouponItem item) {
        String scope = coupon.getScope();
        List<Long> ids = coupon.getScopeIds();
        if (scope == null || "ALL".equals(scope)) {
            return true;
        }
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        return switch (scope) {
            case "SERVICE" -> "SERVICE".equals(item.itemType()) && ids.contains(item.itemId());
            case "GOODS" -> "GOODS".equals(item.itemType()) && ids.contains(item.itemId());
            case "CATEGORY" -> "SERVICE".equals(item.itemType()) && item.categoryId() != null && ids.contains(item.categoryId());
            default -> true;
        };
    }

    @Transactional
    public void markCouponUsed(Long couponUserId, Long orderId) {
        MktCouponUser cu = couponUserMapper.selectById(couponUserId);
        if (cu == null || !"UNUSED".equals(cu.getStatus())) {
            throw BizException.badRequest("优惠券状态异常，无法核销");
        }
        cu.setStatus("USED");
        cu.setUsedAt(TimeUtils.now());
        cu.setOrderId(orderId);
        couponUserMapper.updateById(cu);
        MktCoupon coupon = couponMapper.selectById(cu.getCouponId());
        if (coupon != null) {
            coupon.setUsedCount((coupon.getUsedCount() == null ? 0 : coupon.getUsedCount()) + 1);
            couponMapper.updateById(coupon);
        }
    }

    @Transactional
    public void restoreCoupon(Long couponUserId) {
        if (couponUserId == null) {
            return;
        }
        MktCouponUser cu = couponUserMapper.selectById(couponUserId);
        if (cu == null || !"USED".equals(cu.getStatus())) {
            return;
        }
        cu.setStatus("UNUSED");
        cu.setUsedAt(null);
        cu.setOrderId(null);
        couponUserMapper.updateById(cu);
        MktCoupon coupon = couponMapper.selectById(cu.getCouponId());
        if (coupon != null) {
            coupon.setUsedCount(Math.max(0, (coupon.getUsedCount() == null ? 0 : coupon.getUsedCount()) - 1));
            couponMapper.updateById(coupon);
        }
    }

    // ==================== 营销活动 ====================

    public PageResult<MktActivity> activityPage(String keyword, String activityType, Integer status, long page, long size) {
        LambdaQueryWrapper<MktActivity> wrapper = new LambdaQueryWrapper<MktActivity>()
                .like(StringUtils.hasText(keyword), MktActivity::getName, keyword)
                .eq(StringUtils.hasText(activityType), MktActivity::getActivityType, activityType)
                .eq(status != null, MktActivity::getStatus, status)
                .orderByDesc(MktActivity::getCreatedAt);
        Page<MktActivity> result = activityMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return PageResult.of(result);
    }

    @Transactional
    public MktActivity saveActivity(Long id, ActivitySaveRequest req) {
        if (req.getEndAt().isBefore(req.getStartAt())) {
            throw BizException.badRequest("结束时间必须晚于开始时间");
        }
        if (id == null) {
            MktActivity activity = new MktActivity();
            activity.setTenantId(TenantContext.getTenantId());
            applyActivity(activity, req);
            activityMapper.insert(activity);
            return activity;
        }
        MktActivity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw BizException.notFound("营销活动不存在");
        }
        applyActivity(activity, req);
        activityMapper.updateById(activity);
        return activity;
    }

    private void applyActivity(MktActivity activity, ActivitySaveRequest req) {
        activity.setName(req.getName().trim());
        activity.setActivityType(req.getActivityType());
        activity.setDescription(req.getDescription());
        activity.setRuleJson(req.getRuleJson());
        activity.setStartAt(req.getStartAt());
        activity.setEndAt(req.getEndAt());
        activity.setApplicableStores(req.getApplicableStores());
        activity.setStatus(req.getStatus() == null ? 1 : req.getStatus());
    }

    @Transactional
    public void deleteActivity(Long id) {
        if (activityMapper.selectById(id) == null) {
            throw BizException.notFound("营销活动不存在");
        }
        activityMapper.deleteById(id);
    }

    public PageResult<Map<String, Object>> activityRecords(Long activityId, long page, long size) {
        LambdaQueryWrapper<MktActivityRecord> wrapper = new LambdaQueryWrapper<MktActivityRecord>()
                .eq(activityId != null, MktActivityRecord::getActivityId, activityId)
                .orderByDesc(MktActivityRecord::getCreatedAt);
        Page<MktActivityRecord> result = activityRecordMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        Map<Long, MktActivity> activityMap = activityMapper.selectList(null).stream().collect(Collectors.toMap(MktActivity::getId, a -> a));
        List<Map<String, Object>> records = new ArrayList<>();
        for (MktActivityRecord r : result.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("activityId", r.getActivityId());
            MktActivity activity = activityMap.get(r.getActivityId());
            m.put("activityName", activity == null ? null : activity.getName());
            m.put("activityType", activity == null ? null : activity.getActivityType());
            m.put("customerId", r.getCustomerId());
            m.put("orderId", r.getOrderId());
            m.put("cardId", r.getCardId());
            m.put("discountAmount", r.getDiscountAmount());
            m.put("description", r.getDescription());
            m.put("createdAt", r.getCreatedAt());
            records.add(m);
        }
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    /**
     * 储值赠送活动：按充值金额匹配阶梯赠送
     */
    @Transactional
    public RechargeGift applyRechargeGift(BigDecimal rechargeAmount, Long storeId, Long customerId, Long cardId) {
        OffsetDateTime now = TimeUtils.now();
        List<MktActivity> activities = activityMapper.selectList(new LambdaQueryWrapper<MktActivity>()
                .eq(MktActivity::getActivityType, "RECHARGE_GIFT")
                .eq(MktActivity::getStatus, 1)
                .le(MktActivity::getStartAt, now).ge(MktActivity::getEndAt, now));
        BigDecimal bestGift = BigDecimal.ZERO;
        MktActivity bestActivity = null;
        String bestDesc = null;
        for (MktActivity activity : activities) {
            if (activity.getApplicableStores() != null && !activity.getApplicableStores().isEmpty()
                    && storeId != null && !activity.getApplicableStores().contains(storeId)) {
                continue;
            }
            if (activity.getRuleJson() == null) {
                continue;
            }
            Object tiersObj = activity.getRuleJson().get("tiers");
            if (!(tiersObj instanceof List<?> tiers)) {
                continue;
            }
            for (Object tierObj : tiers) {
                if (!(tierObj instanceof Map<?, ?> tier)) {
                    continue;
                }
                BigDecimal threshold = toDecimal(tier.get("amount"));
                BigDecimal gift = toDecimal(tier.get("gift"));
                if (threshold != null && gift != null && rechargeAmount.compareTo(threshold) >= 0 && gift.compareTo(bestGift) > 0) {
                    bestGift = gift;
                    bestActivity = activity;
                    bestDesc = activity.getName() + "：充值满 " + threshold.stripTrailingZeros().toPlainString() + " 元赠送 " + gift.stripTrailingZeros().toPlainString() + " 元";
                }
            }
        }
        if (bestActivity != null && bestGift.compareTo(BigDecimal.ZERO) > 0) {
            MktActivityRecord record = new MktActivityRecord();
            record.setTenantId(TenantContext.getTenantId());
            record.setActivityId(bestActivity.getId());
            record.setCustomerId(customerId);
            record.setCardId(cardId);
            record.setDiscountAmount(bestGift);
            record.setDescription(bestDesc);
            record.setCreatedAt(now);
            activityRecordMapper.insert(record);
            return new RechargeGift(bestGift, bestActivity.getId(), bestDesc);
        }
        return new RechargeGift(BigDecimal.ZERO, null, null);
    }

    private BigDecimal toDecimal(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
