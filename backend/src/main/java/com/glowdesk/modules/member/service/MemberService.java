package com.glowdesk.modules.member.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.NoGenerator;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.marketing.service.MarketingService;
import com.glowdesk.modules.member.dto.AdjustCardRequest;
import com.glowdesk.modules.member.dto.CardRefundRequest;
import com.glowdesk.modules.member.dto.LevelSaveRequest;
import com.glowdesk.modules.member.dto.OpenCardRequest;
import com.glowdesk.modules.member.dto.PointsAdjustRequest;
import com.glowdesk.modules.member.dto.RechargeRequest;
import com.glowdesk.modules.member.entity.MemCard;
import com.glowdesk.modules.member.entity.MemCardItem;
import com.glowdesk.modules.member.entity.MemCardTransaction;
import com.glowdesk.modules.member.entity.MemLevel;
import com.glowdesk.modules.member.entity.MemPointsLog;
import com.glowdesk.modules.member.mapper.MemCardItemMapper;
import com.glowdesk.modules.member.mapper.MemCardMapper;
import com.glowdesk.modules.member.mapper.MemCardTransactionMapper;
import com.glowdesk.modules.member.mapper.MemLevelMapper;
import com.glowdesk.modules.member.mapper.MemPointsLogMapper;
import com.glowdesk.modules.service.entity.SvcService;
import com.glowdesk.modules.service.mapper.SvcServiceMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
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
public class MemberService {

    private final MemLevelMapper levelMapper;
    private final MemCardMapper cardMapper;
    private final MemCardItemMapper cardItemMapper;
    private final MemCardTransactionMapper txMapper;
    private final MemPointsLogMapper pointsLogMapper;
    private final CrmCustomerMapper customerMapper;
    private final SvcServiceMapper svcServiceMapper;
    private final MarketingService marketingService;

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean isTimesCard(String cardType) {
        return "TIMES".equals(cardType) || "PACKAGE".equals(cardType);
    }

    private void requireTenant() {
        if (TenantContext.getTenantId() == null) {
            throw new BizException(400, "缺少租户上下文");
        }
    }

    private CrmCustomer requireCustomer(Long customerId) {
        CrmCustomer customer = customerId == null ? null : customerMapper.selectById(customerId);
        if (customer == null) {
            throw new BizException(404, "客户不存在");
        }
        return customer;
    }

    private MemCard requireCard(Long cardId) {
        MemCard card = cardId == null ? null : cardMapper.selectById(cardId);
        if (card == null) {
            throw new BizException(404, "会员卡不存在");
        }
        return card;
    }

    private MemCard lockCard(Long cardId) {
        MemCard card = cardId == null ? null : cardMapper.selectForUpdate(cardId, TenantContext.getTenantId());
        if (card == null) {
            throw new BizException(404, "会员卡不存在");
        }
        return card;
    }

    private void assertCardUsable(MemCard card) {
        if (!"ACTIVE".equals(card.getStatus())) {
            throw new BizException(400, "会员卡当前状态不可用：" + card.getStatus());
        }
        if (card.getExpireAt() != null && card.getExpireAt().isBefore(TimeUtils.now())) {
            throw new BizException(400, "会员卡已过期");
        }
    }

    private void recalcCustomerBalance(Long customerId) {
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null) {
            return;
        }
        List<MemCard> cards = cardMapper.selectList(new LambdaQueryWrapper<MemCard>()
                .eq(MemCard::getCustomerId, customerId)
                .in(MemCard::getStatus, List.of("ACTIVE", "FROZEN")));
        BigDecimal total = cards.stream().map(c -> nz(c.getBalance())).reduce(BigDecimal.ZERO, BigDecimal::add);
        customer.setBalance(scale(total));
        customerMapper.updateById(customer);
    }

    // ======================== 会员等级 ========================

    public List<MemLevel> levelList() {
        return levelMapper.selectList(new LambdaQueryWrapper<MemLevel>()
                .orderByAsc(MemLevel::getRank).orderByAsc(MemLevel::getId));
    }

    @Transactional(rollbackFor = Exception.class)
    public MemLevel saveLevel(Long id, LevelSaveRequest req) {
        requireTenant();
        MemLevel level = id == null ? new MemLevel() : levelMapper.selectById(id);
        if (level == null) {
            throw new BizException(404, "会员等级不存在");
        }
        level.setLevelName(req.getLevelName().trim());
        level.setRank(req.getRank());
        level.setDiscount(scale(req.getDiscount()));
        level.setPointsRate(req.getPointsRate() == null ? BigDecimal.ONE : req.getPointsRate());
        level.setUpgradeThreshold(scale(req.getUpgradeThreshold()));
        level.setColor(req.getColor());
        level.setBenefits(req.getBenefits());
        level.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        if (id == null) {
            level.setTenantId(TenantContext.getTenantId());
            levelMapper.insert(level);
        } else {
            levelMapper.updateById(level);
        }
        return level;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteLevel(Long id) {
        requireTenant();
        MemLevel level = levelMapper.selectById(id);
        if (level == null) {
            throw new BizException(404, "会员等级不存在");
        }
        Long count = customerMapper.selectCount(new LambdaQueryWrapper<CrmCustomer>().eq(CrmCustomer::getLevelId, id));
        if (count != null && count > 0) {
            throw new BizException(400, "该等级下仍有会员，无法删除");
        }
        levelMapper.deleteById(id);
    }

    // ======================== 会员卡查询 ========================

    public PageResult<Map<String, Object>> cardPage(Long customerId, String keyword, String cardType,
                                                    String status, Long storeId, long page, long size) {
        LambdaQueryWrapper<MemCard> qw = new LambdaQueryWrapper<MemCard>()
                .eq(customerId != null, MemCard::getCustomerId, customerId)
                .eq(StringUtils.hasText(cardType), MemCard::getCardType, cardType)
                .eq(StringUtils.hasText(status), MemCard::getStatus, status)
                .eq(storeId != null, MemCard::getStoreId, storeId)
                .like(StringUtils.hasText(keyword), MemCard::getCardNo, keyword)
                .orderByDesc(MemCard::getId);
        Page<MemCard> result = cardMapper.selectPage(new Page<>(page, size), qw);

        Map<Long, CrmCustomer> customerMap = new HashMap<>();
        Set<Long> customerIds = result.getRecords().stream().map(MemCard::getCustomerId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!customerIds.isEmpty()) {
            customerMap = customerMapper.selectBatchIds(customerIds).stream()
                    .collect(Collectors.toMap(CrmCustomer::getId, c -> c));
        }
        List<Map<String, Object>> records = new ArrayList<>();
        for (MemCard card : result.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", card.getId());
            m.put("customerId", card.getCustomerId());
            CrmCustomer customer = customerMap.get(card.getCustomerId());
            m.put("customerName", customer == null ? null : customer.getName());
            m.put("customerPhone", customer == null ? null : customer.getPhone());
            m.put("storeId", card.getStoreId());
            m.put("cardNo", card.getCardNo());
            m.put("cardType", card.getCardType());
            m.put("cardName", card.getCardName());
            m.put("balance", card.getBalance());
            m.put("giftBalance", card.getGiftBalance());
            m.put("principalBalance", card.getPrincipalBalance());
            m.put("totalRecharge", card.getTotalRecharge());
            m.put("totalGift", card.getTotalGift());
            m.put("remainingTimes", card.getRemainingTimes());
            m.put("totalTimes", card.getTotalTimes());
            m.put("status", card.getStatus());
            m.put("expireAt", card.getExpireAt());
            m.put("openedAt", card.getOpenedAt());
            m.put("remark", card.getRemark());
            records.add(m);
        }
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    public Map<String, Object> cardDetail(Long id) {
        MemCard card = requireCard(id);
        CrmCustomer customer = customerMapper.selectById(card.getCustomerId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("card", card);
        m.put("customerName", customer == null ? null : customer.getName());
        m.put("customerPhone", customer == null ? null : customer.getPhone());
        m.put("items", cardItemMapper.selectList(new LambdaQueryWrapper<MemCardItem>().eq(MemCardItem::getCardId, id)));
        m.put("transactions", txMapper.selectList(new LambdaQueryWrapper<MemCardTransaction>()
                .eq(MemCardTransaction::getCardId, id)
                .orderByDesc(MemCardTransaction::getId)
                .last("LIMIT 50")));
        return m;
    }

    public List<Map<String, Object>> customerCards(Long customerId) {
        List<MemCard> cards = cardMapper.selectList(new LambdaQueryWrapper<MemCard>()
                .eq(MemCard::getCustomerId, customerId)
                .orderByDesc(MemCard::getId));
        Map<Long, List<MemCardItem>> itemMap = new HashMap<>();
        if (!cards.isEmpty()) {
            List<Long> cardIds = cards.stream().map(MemCard::getId).toList();
            List<MemCardItem> items = cardItemMapper.selectList(new LambdaQueryWrapper<MemCardItem>().in(MemCardItem::getCardId, cardIds));
            itemMap = items.stream().collect(Collectors.groupingBy(MemCardItem::getCardId));
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (MemCard card : cards) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", card.getId());
            m.put("cardNo", card.getCardNo());
            m.put("cardType", card.getCardType());
            m.put("cardName", card.getCardName());
            m.put("balance", card.getBalance());
            m.put("giftBalance", card.getGiftBalance());
            m.put("remainingTimes", card.getRemainingTimes());
            m.put("status", card.getStatus());
            m.put("expireAt", card.getExpireAt());
            m.put("items", itemMap.getOrDefault(card.getId(), List.of()));
            list.add(m);
        }
        return list;
    }

    public PageResult<MemCardTransaction> transactionPage(Long cardId, Long customerId, String txType, long page, long size) {
        LambdaQueryWrapper<MemCardTransaction> qw = new LambdaQueryWrapper<MemCardTransaction>()
                .eq(cardId != null, MemCardTransaction::getCardId, cardId)
                .eq(customerId != null, MemCardTransaction::getCustomerId, customerId)
                .eq(StringUtils.hasText(txType), MemCardTransaction::getTxType, txType)
                .orderByDesc(MemCardTransaction::getId);
        Page<MemCardTransaction> result = txMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    // ======================== 开卡 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> openCard(OpenCardRequest req) {
        requireTenant();
        CrmCustomer customer = requireCustomer(req.getCustomerId());
        String cardType = req.getCardType().trim().toUpperCase();
        if (!Set.of("STORED_VALUE", "TIMES", "PACKAGE").contains(cardType)) {
            throw new BizException(400, "不支持的会员卡类型");
        }
        Long storeId = req.getStoreId() != null ? req.getStoreId() : TenantContext.getStoreId();

        List<MemCardItem> items = new ArrayList<>();
        int totalTimes = 0;
        if (isTimesCard(cardType)) {
            if (req.getItems() == null || req.getItems().isEmpty()) {
                throw new BizException(400, "次卡/套餐卡必须配置服务次数");
            }
            for (OpenCardRequest.Item it : req.getItems()) {
                SvcService svc = svcServiceMapper.selectById(it.getServiceId());
                if (svc == null) {
                    throw new BizException(404, "服务项目不存在：" + it.getServiceId());
                }
                if (it.getTimes() == null || it.getTimes() <= 0) {
                    throw new BizException(400, "次数必须大于 0");
                }
                MemCardItem item = new MemCardItem();
                item.setTenantId(TenantContext.getTenantId());
                item.setServiceId(svc.getId());
                item.setServiceName(svc.getName());
                item.setTotalTimes(it.getTimes());
                item.setUsedTimes(0);
                items.add(item);
                totalTimes += it.getTimes();
            }
        }

        MemCard card = new MemCard();
        card.setTenantId(TenantContext.getTenantId());
        card.setCustomerId(customer.getId());
        card.setStoreId(storeId);
        card.setCardNo(NoGenerator.next("MC"));
        card.setCardType(cardType);
        card.setCardName(StringUtils.hasText(req.getCardName()) ? req.getCardName().trim()
                : (isTimesCard(cardType) ? (cardType.equals("PACKAGE") ? "套餐卡" : "次卡") : "储值卡"));
        card.setBalance(BigDecimal.ZERO.setScale(2));
        card.setGiftBalance(BigDecimal.ZERO.setScale(2));
        card.setPrincipalBalance(BigDecimal.ZERO.setScale(2));
        card.setTotalRecharge(BigDecimal.ZERO.setScale(2));
        card.setTotalGift(BigDecimal.ZERO.setScale(2));
        if (isTimesCard(cardType)) {
            card.setTotalTimes(totalTimes);
            card.setRemainingTimes(totalTimes);
        }
        card.setStatus("ACTIVE");
        card.setExpireAt(req.getExpireAt());
        card.setOpenedAt(TimeUtils.now());
        card.setRemark(req.getRemark());
        cardMapper.insert(card);

        for (MemCardItem item : items) {
            item.setCardId(card.getId());
            cardItemMapper.insert(item);
        }
        recalcCustomerBalance(customer.getId());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("card", card);
        resp.put("items", items);
        return resp;
    }

    // ======================== 充值 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> recharge(RechargeRequest req) {
        requireTenant();
        String idem = StringUtils.hasText(req.getIdempotentKey()) ? req.getIdempotentKey().trim() : null;
        if (idem != null) {
            MemCardTransaction existing = txMapper.selectOne(new LambdaQueryWrapper<MemCardTransaction>()
                    .eq(MemCardTransaction::getIdempotentKey, idem).last("LIMIT 1"));
            if (existing != null) {
                Map<String, Object> resp = new LinkedHashMap<>();
                resp.put("card", cardMapper.selectById(existing.getCardId()));
                resp.put("transaction", existing);
                resp.put("duplicated", true);
                return resp;
            }
        }
        MemCard card = lockCard(req.getCardId());
        if (isTimesCard(card.getCardType())) {
            throw new BizException(400, "次卡/套餐卡不支持储值充值");
        }
        assertCardUsable(card);

        BigDecimal amount = scale(req.getAmount());
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "充值金额必须大于 0");
        }
        BigDecimal gift;
        if (req.getGiftAmount() != null) {
            gift = scale(req.getGiftAmount());
        } else {
            BigDecimal activityGift = marketingService.applyRechargeGift(amount, card.getStoreId(), card.getCustomerId(), card.getId()).gift();
            gift = scale(activityGift);
        }
        if (gift.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(400, "赠送金额不能为负");
        }

        BigDecimal balBefore = nz(card.getBalance());
        BigDecimal giftBefore = nz(card.getGiftBalance());
        card.setBalance(scale(balBefore.add(amount).add(gift)));
        card.setGiftBalance(scale(giftBefore.add(gift)));
        card.setPrincipalBalance(scale(nz(card.getPrincipalBalance()).add(amount)));
        card.setTotalRecharge(scale(nz(card.getTotalRecharge()).add(amount)));
        card.setTotalGift(scale(nz(card.getTotalGift()).add(gift)));
        cardMapper.updateById(card);

        MemCardTransaction tx = new MemCardTransaction();
        tx.setTenantId(TenantContext.getTenantId());
        tx.setCardId(card.getId());
        tx.setCustomerId(card.getCustomerId());
        tx.setStoreId(card.getStoreId());
        tx.setTxNo(NoGenerator.next("TX"));
        tx.setTxType("RECHARGE");
        tx.setAmount(amount);
        tx.setGiftAmount(gift);
        tx.setBalanceBefore(scale(balBefore));
        tx.setBalanceAfter(card.getBalance());
        tx.setGiftBefore(scale(giftBefore));
        tx.setGiftAfter(card.getGiftBalance());
        tx.setTimesChange(0);
        tx.setOperatorId(TenantContext.getUserId());
        tx.setIdempotentKey(idem);
        tx.setRemark(StringUtils.hasText(req.getPayChannel()) ? ("支付方式：" + req.getPayChannel() + (StringUtils.hasText(req.getRemark()) ? "；" + req.getRemark() : "")) : req.getRemark());
        tx.setCreatedAt(TimeUtils.now());
        txMapper.insert(tx);

        recalcCustomerBalance(card.getCustomerId());
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("card", card);
        resp.put("transaction", tx);
        resp.put("giftAmount", gift);
        return resp;
    }

    // ======================== 退卡 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> refundCard(Long cardId, CardRefundRequest req) {
        requireTenant();
        String idem = StringUtils.hasText(req.getIdempotentKey()) ? req.getIdempotentKey().trim() : null;
        if (idem != null) {
            MemCardTransaction existing = txMapper.selectOne(new LambdaQueryWrapper<MemCardTransaction>()
                    .eq(MemCardTransaction::getIdempotentKey, idem).last("LIMIT 1"));
            if (existing != null) {
                return Map.of("card", cardMapper.selectById(existing.getCardId()), "transaction", existing, "duplicated", true);
            }
        }
        MemCard card = lockCard(cardId);
        if (!"ACTIVE".equals(card.getStatus())) {
            throw new BizException(400, "会员卡当前状态不可退卡：" + card.getStatus());
        }
        boolean closeCard = Boolean.TRUE.equals(req.getCloseCard());
        BigDecimal balanceBefore = nz(card.getBalance());
        BigDecimal giftBefore = nz(card.getGiftBalance());
        BigDecimal principalBefore = nz(card.getPrincipalBalance());

        if (isTimesCard(card.getCardType())) {
            if (!closeCard) {
                throw new BizException(400, "次卡/套餐卡仅支持整卡退卡");
            }
            int timesBefore = card.getRemainingTimes() == null ? 0 : card.getRemainingTimes();
            card.setRemainingTimes(0);
            card.setStatus("REFUNDED");
            cardMapper.updateById(card);

            MemCardTransaction tx = new MemCardTransaction();
            tx.setTenantId(TenantContext.getTenantId());
            tx.setCardId(card.getId());
            tx.setCustomerId(card.getCustomerId());
            tx.setStoreId(card.getStoreId());
            tx.setTxNo(NoGenerator.next("TX"));
            tx.setTxType("RECHARGE_REFUND");
            tx.setAmount(BigDecimal.ZERO.setScale(2));
            tx.setGiftAmount(BigDecimal.ZERO.setScale(2));
            tx.setBalanceBefore(scale(balanceBefore));
            tx.setBalanceAfter(scale(balanceBefore));
            tx.setGiftBefore(scale(giftBefore));
            tx.setGiftAfter(scale(giftBefore));
            tx.setTimesChange(-timesBefore);
            tx.setTimesBefore(timesBefore);
            tx.setTimesAfter(0);
            tx.setOperatorId(TenantContext.getUserId());
            tx.setIdempotentKey(idem);
            tx.setRemark(req.getReason());
            tx.setCreatedAt(TimeUtils.now());
            txMapper.insert(tx);
            recalcCustomerBalance(card.getCustomerId());
            return Map.of("card", card, "transaction", tx, "refundAmount", BigDecimal.ZERO);
        }

        BigDecimal principalRefund;
        if (closeCard) {
            principalRefund = principalBefore;
        } else {
            if (req.getAmount() == null || req.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(400, "请输入退款金额");
            }
            principalRefund = scale(req.getAmount());
            if (principalRefund.compareTo(principalBefore) > 0) {
                throw new BizException(400, "退款本金不能超过剩余本金 " + principalBefore.stripTrailingZeros().toPlainString());
            }
            if (principalRefund.compareTo(balanceBefore) > 0) {
                throw new BizException(400, "退款金额不能超过卡内余额");
            }
        }
        if (principalRefund.compareTo(balanceBefore) > 0) {
            throw new BizException(400, "退款金额不能超过卡内余额");
        }
        // 按本金/赠送比例追回赠送金额
        BigDecimal giftDeduct = BigDecimal.ZERO.setScale(2);
        if (closeCard) {
            giftDeduct = scale(giftBefore);
        } else if (principalBefore.compareTo(BigDecimal.ZERO) > 0 && giftBefore.compareTo(BigDecimal.ZERO) > 0) {
            giftDeduct = principalRefund.multiply(giftBefore)
                    .divide(principalBefore, 2, RoundingMode.HALF_UP);
        }
        BigDecimal maxGiftDeduct = balanceBefore.subtract(principalRefund).max(BigDecimal.ZERO);
        if (giftDeduct.compareTo(maxGiftDeduct) > 0) {
            giftDeduct = scale(maxGiftDeduct);
        }
        if (giftDeduct.compareTo(giftBefore) > 0) {
            giftDeduct = scale(giftBefore);
        }

        BigDecimal balanceAfter = scale(balanceBefore.subtract(principalRefund).subtract(giftDeduct));
        BigDecimal giftAfter = scale(giftBefore.subtract(giftDeduct));
        BigDecimal principalAfter = scale(principalBefore.subtract(principalRefund));
        card.setBalance(balanceAfter);
        card.setGiftBalance(giftAfter);
        card.setPrincipalBalance(principalAfter);
        if (closeCard && balanceAfter.compareTo(BigDecimal.ZERO) == 0) {
            card.setStatus("REFUNDED");
        }
        cardMapper.updateById(card);

        MemCardTransaction tx = new MemCardTransaction();
        tx.setTenantId(TenantContext.getTenantId());
        tx.setCardId(card.getId());
        tx.setCustomerId(card.getCustomerId());
        tx.setStoreId(card.getStoreId());
        tx.setTxNo(NoGenerator.next("TX"));
        tx.setTxType("RECHARGE_REFUND");
        tx.setAmount(principalRefund.negate());
        tx.setGiftAmount(giftDeduct.negate());
        tx.setBalanceBefore(scale(balanceBefore));
        tx.setBalanceAfter(balanceAfter);
        tx.setGiftBefore(scale(giftBefore));
        tx.setGiftAfter(giftAfter);
        tx.setTimesChange(0);
        tx.setOperatorId(TenantContext.getUserId());
        tx.setIdempotentKey(idem);
        tx.setRemark(req.getReason());
        tx.setCreatedAt(TimeUtils.now());
        txMapper.insert(tx);

        recalcCustomerBalance(card.getCustomerId());
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("card", card);
        resp.put("transaction", tx);
        resp.put("refundAmount", principalRefund);
        resp.put("giftDeduct", giftDeduct);
        return resp;
    }

    // ======================== 余额/次数调整 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> adjustCard(Long cardId, AdjustCardRequest req) {
        requireTenant();
        MemCard card = lockCard(cardId);
        if (!"ACTIVE".equals(card.getStatus())) {
            throw new BizException(400, "会员卡当前状态不可调整：" + card.getStatus());
        }
        BigDecimal delta = scale(req.getAmount() == null ? BigDecimal.ZERO : req.getAmount());
        int timesDelta = req.getTimesDelta() == null ? 0 : req.getTimesDelta();
        if (delta.compareTo(BigDecimal.ZERO) == 0 && timesDelta == 0) {
            throw new BizException(400, "调整金额与次数不能同时为 0");
        }
        int timesBefore = card.getRemainingTimes() == null ? 0 : card.getRemainingTimes();
        int timesAfter = timesBefore;
        if (isTimesCard(card.getCardType())) {
            if (timesDelta == 0) {
                throw new BizException(400, "次卡/套餐卡请调整次数");
            }
            timesAfter = timesBefore + timesDelta;
            if (timesAfter < 0) {
                throw new BizException(400, "调整后剩余次数不能为负");
            }
            if (timesAfter > (card.getTotalTimes() == null ? 0 : card.getTotalTimes())) {
                card.setTotalTimes(timesAfter);
            }
            card.setRemainingTimes(timesAfter);
            cardMapper.updateById(card);
        } else {
            if (delta.compareTo(BigDecimal.ZERO) == 0) {
                throw new BizException(400, "储值卡请调整余额");
            }
            BigDecimal balBefore = nz(card.getBalance());
            BigDecimal balAfter = scale(balBefore.add(delta));
            if (balAfter.compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(400, "调整后余额不能为负");
            }
            card.setBalance(balAfter);
            card.setPrincipalBalance(scale(nz(card.getPrincipalBalance()).add(delta).max(BigDecimal.ZERO)));
            cardMapper.updateById(card);
        }

        MemCardTransaction tx = new MemCardTransaction();
        tx.setTenantId(TenantContext.getTenantId());
        tx.setCardId(card.getId());
        tx.setCustomerId(card.getCustomerId());
        tx.setStoreId(card.getStoreId());
        tx.setTxNo(NoGenerator.next("TX"));
        tx.setTxType("ADJUST");
        tx.setAmount(delta);
        tx.setGiftAmount(BigDecimal.ZERO.setScale(2));
        tx.setBalanceBefore(scale(isTimesCard(card.getCardType()) ? card.getBalance() : card.getBalance().subtract(delta)));
        tx.setBalanceAfter(scale(card.getBalance()));
        tx.setGiftBefore(scale(card.getGiftBalance()));
        tx.setGiftAfter(scale(card.getGiftBalance()));
        tx.setTimesChange(timesDelta);
        tx.setTimesBefore(timesBefore);
        tx.setTimesAfter(timesAfter);
        tx.setOperatorId(TenantContext.getUserId());
        tx.setRemark(req.getRemark());
        tx.setCreatedAt(TimeUtils.now());
        txMapper.insert(tx);
        if (!isTimesCard(card.getCardType())) {
            recalcCustomerBalance(card.getCustomerId());
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("card", card);
        resp.put("transaction", tx);
        return resp;
    }

    // ======================== 余额消费/退款（供收银调用） ========================

    /**
     * 会员余额支付：赠送余额优先扣减，再扣本金；返回支付流水（含 id 以便退款回退）
     */
    @Transactional(rollbackFor = Exception.class)
    public MemCardTransaction consumeByBalance(Long cardId, BigDecimal payAmount, Long orderId, String idempotentKey) {
        requireTenant();
        BigDecimal amount = scale(payAmount);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "支付金额必须大于 0");
        }
        String idem = StringUtils.hasText(idempotentKey) ? idempotentKey.trim() : null;
        if (idem != null) {
            MemCardTransaction existing = txMapper.selectOne(new LambdaQueryWrapper<MemCardTransaction>()
                    .eq(MemCardTransaction::getIdempotentKey, idem).last("LIMIT 1"));
            if (existing != null) {
                return existing;
            }
        }
        MemCard card = lockCard(cardId);
        if (isTimesCard(card.getCardType())) {
            throw new BizException(400, "次卡/套餐卡不支持余额支付");
        }
        assertCardUsable(card);
        BigDecimal balBefore = nz(card.getBalance());
        if (balBefore.compareTo(amount) < 0) {
            throw new BizException(400, "会员卡余额不足，当前余额 " + balBefore.stripTrailingZeros().toPlainString() + " 元");
        }
        BigDecimal giftBefore = nz(card.getGiftBalance());
        BigDecimal principalBefore = nz(card.getPrincipalBalance());
        BigDecimal giftUsed = giftBefore.min(amount);
        BigDecimal principalUsed = amount.subtract(giftUsed);
        if (principalUsed.compareTo(principalBefore) > 0) {
            // 理论上 balance = principal + gift，这里兜底
            principalUsed = principalBefore;
            giftUsed = amount.subtract(principalUsed);
        }
        card.setBalance(scale(balBefore.subtract(amount)));
        card.setGiftBalance(scale(giftBefore.subtract(giftUsed)));
        card.setPrincipalBalance(scale(principalBefore.subtract(principalUsed)));
        cardMapper.updateById(card);

        MemCardTransaction tx = new MemCardTransaction();
        tx.setTenantId(TenantContext.getTenantId());
        tx.setCardId(card.getId());
        tx.setCustomerId(card.getCustomerId());
        tx.setStoreId(card.getStoreId());
        tx.setTxNo(NoGenerator.next("TX"));
        tx.setTxType("CONSUME");
        tx.setAmount(principalUsed.negate());
        tx.setGiftAmount(giftUsed.negate());
        tx.setBalanceBefore(scale(balBefore));
        tx.setBalanceAfter(card.getBalance());
        tx.setGiftBefore(scale(giftBefore));
        tx.setGiftAfter(card.getGiftBalance());
        tx.setTimesChange(0);
        tx.setOrderId(orderId);
        tx.setOperatorId(TenantContext.getUserId());
        tx.setIdempotentKey(idem);
        tx.setRemark("订单支付扣款");
        tx.setCreatedAt(TimeUtils.now());
        txMapper.insert(tx);
        recalcCustomerBalance(card.getCustomerId());
        return tx;
    }

    /**
     * 按原消费流水回退余额（订单退款使用），按原本金/赠送比例恢复。
     * refundAmount 为空或大于等于原消费金额时全额回退，否则按比例回退部分金额。
     */
    @Transactional(rollbackFor = Exception.class)
    public MemCardTransaction refundBalanceConsume(Long consumeTxId, BigDecimal refundAmount, Long orderId, String idempotentKey, String remark) {
        requireTenant();
        String idem = StringUtils.hasText(idempotentKey) ? idempotentKey.trim() : null;
        if (idem != null) {
            MemCardTransaction existing = txMapper.selectOne(new LambdaQueryWrapper<MemCardTransaction>()
                    .eq(MemCardTransaction::getIdempotentKey, idem).last("LIMIT 1"));
            if (existing != null) {
                return existing;
            }
        }
        MemCardTransaction origin = consumeTxId == null ? null : txMapper.selectById(consumeTxId);
        if (origin == null || !"CONSUME".equals(origin.getTxType())) {
            throw new BizException(404, "会员余额消费流水不存在");
        }
        BigDecimal originPrincipal = nz(origin.getAmount()).abs();
        BigDecimal originGift = nz(origin.getGiftAmount()).abs();
        BigDecimal originTotal = originPrincipal.add(originGift);
        if (originTotal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "原消费流水金额异常，无法回退");
        }
        BigDecimal requested = refundAmount == null ? originTotal : scale(refundAmount);
        if (requested.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "退款金额必须大于 0");
        }
        BigDecimal restorePrincipal;
        BigDecimal restoreGift;
        if (requested.compareTo(originTotal) >= 0) {
            restorePrincipal = originPrincipal;
            restoreGift = originGift;
        } else {
            restoreGift = requested.multiply(originGift).divide(originTotal, 2, RoundingMode.HALF_UP);
            if (restoreGift.compareTo(originGift) > 0) {
                restoreGift = originGift;
            }
            restorePrincipal = requested.subtract(restoreGift);
            if (restorePrincipal.compareTo(originPrincipal) > 0) {
                restorePrincipal = originPrincipal;
                restoreGift = requested.subtract(restorePrincipal);
            }
        }
        BigDecimal restore = restorePrincipal.add(restoreGift);
        MemCard card = lockCard(origin.getCardId());
        BigDecimal balBefore = nz(card.getBalance());
        BigDecimal giftBefore = nz(card.getGiftBalance());
        card.setBalance(scale(balBefore.add(restore)));
        card.setGiftBalance(scale(giftBefore.add(restoreGift)));
        card.setPrincipalBalance(scale(nz(card.getPrincipalBalance()).add(restorePrincipal)));
        cardMapper.updateById(card);

        MemCardTransaction tx = new MemCardTransaction();
        tx.setTenantId(TenantContext.getTenantId());
        tx.setCardId(card.getId());
        tx.setCustomerId(card.getCustomerId());
        tx.setStoreId(card.getStoreId());
        tx.setTxNo(NoGenerator.next("TX"));
        tx.setTxType("REFUND");
        tx.setAmount(restorePrincipal);
        tx.setGiftAmount(restoreGift);
        tx.setBalanceBefore(scale(balBefore));
        tx.setBalanceAfter(card.getBalance());
        tx.setGiftBefore(scale(giftBefore));
        tx.setGiftAfter(card.getGiftBalance());
        tx.setTimesChange(0);
        tx.setOrderId(orderId);
        tx.setRelatedTxId(origin.getId());
        tx.setOperatorId(TenantContext.getUserId());
        tx.setIdempotentKey(idem);
        tx.setRemark(remark == null ? "订单退款退回余额" : remark);
        tx.setCreatedAt(TimeUtils.now());
        txMapper.insert(tx);
        recalcCustomerBalance(card.getCustomerId());
        return tx;
    }

    /**
     * 次卡/套餐核销：按服务项目扣减 1 次；返回流水（remark 记录 serviceId 以便回退）
     */
    @Transactional(rollbackFor = Exception.class)
    public MemCardTransaction consumeByTimes(Long cardId, Long serviceId, Long orderId, String idempotentKey) {
        requireTenant();
        String idem = StringUtils.hasText(idempotentKey) ? idempotentKey.trim() : null;
        if (idem != null) {
            MemCardTransaction existing = txMapper.selectOne(new LambdaQueryWrapper<MemCardTransaction>()
                    .eq(MemCardTransaction::getIdempotentKey, idem).last("LIMIT 1"));
            if (existing != null) {
                return existing;
            }
        }
        MemCard card = lockCard(cardId);
        if (!isTimesCard(card.getCardType())) {
            throw new BizException(400, "该卡不是次卡/套餐卡");
        }
        assertCardUsable(card);
        MemCardItem item = cardItemMapper.selectOne(new LambdaQueryWrapper<MemCardItem>()
                .eq(MemCardItem::getCardId, cardId)
                .eq(MemCardItem::getServiceId, serviceId)
                .last("LIMIT 1"));
        if (item == null) {
            throw new BizException(400, "该会员卡不包含此服务项目");
        }
        if (item.remaining() <= 0) {
            throw new BizException(400, "该服务剩余次数不足");
        }
        int timesBefore = card.getRemainingTimes() == null ? 0 : card.getRemainingTimes();
        if (timesBefore <= 0) {
            throw new BizException(400, "会员卡剩余次数不足");
        }
        item.setUsedTimes((item.getUsedTimes() == null ? 0 : item.getUsedTimes()) + 1);
        cardItemMapper.updateById(item);
        card.setRemainingTimes(timesBefore - 1);
        cardMapper.updateById(card);

        MemCardTransaction tx = new MemCardTransaction();
        tx.setTenantId(TenantContext.getTenantId());
        tx.setCardId(card.getId());
        tx.setCustomerId(card.getCustomerId());
        tx.setStoreId(card.getStoreId());
        tx.setTxNo(NoGenerator.next("TX"));
        tx.setTxType("TIMES_DEDUCT");
        tx.setAmount(BigDecimal.ZERO.setScale(2));
        tx.setGiftAmount(BigDecimal.ZERO.setScale(2));
        tx.setBalanceBefore(scale(card.getBalance()));
        tx.setBalanceAfter(scale(card.getBalance()));
        tx.setGiftBefore(scale(card.getGiftBalance()));
        tx.setGiftAfter(scale(card.getGiftBalance()));
        tx.setTimesChange(-1);
        tx.setTimesBefore(timesBefore);
        tx.setTimesAfter(timesBefore - 1);
        tx.setOrderId(orderId);
        tx.setOperatorId(TenantContext.getUserId());
        tx.setIdempotentKey(idem);
        tx.setRemark("次卡核销 serviceId=" + serviceId + " itemId=" + item.getId());
        tx.setCreatedAt(TimeUtils.now());
        txMapper.insert(tx);
        return tx;
    }

    /**
     * 回退次卡核销（订单退款使用）：需要知道原卡、服务项目
     */
    @Transactional(rollbackFor = Exception.class)
    public MemCardTransaction refundTimesConsume(Long originTxId, Long orderId, String idempotentKey, String remark) {
        requireTenant();
        String idem = StringUtils.hasText(idempotentKey) ? idempotentKey.trim() : null;
        if (idem != null) {
            MemCardTransaction existing = txMapper.selectOne(new LambdaQueryWrapper<MemCardTransaction>()
                    .eq(MemCardTransaction::getIdempotentKey, idem).last("LIMIT 1"));
            if (existing != null) {
                return existing;
            }
        }
        MemCardTransaction origin = originTxId == null ? null : txMapper.selectById(originTxId);
        if (origin == null || !"TIMES_DEDUCT".equals(origin.getTxType())) {
            throw new BizException(404, "次卡核销流水不存在");
        }
        MemCard card = lockCard(origin.getCardId());
        Long itemId = parseItemId(origin.getRemark());
        MemCardItem item = itemId == null ? null : cardItemMapper.selectById(itemId);
        if (item == null) {
            throw new BizException(404, "次卡明细不存在，无法回退");
        }
        if (item.getUsedTimes() == null || item.getUsedTimes() <= 0) {
            throw new BizException(400, "次卡明细已无已用次数可回退");
        }
        item.setUsedTimes(item.getUsedTimes() - 1);
        cardItemMapper.updateById(item);
        int timesBefore = card.getRemainingTimes() == null ? 0 : card.getRemainingTimes();
        card.setRemainingTimes(timesBefore + 1);
        cardMapper.updateById(card);

        MemCardTransaction tx = new MemCardTransaction();
        tx.setTenantId(TenantContext.getTenantId());
        tx.setCardId(card.getId());
        tx.setCustomerId(card.getCustomerId());
        tx.setStoreId(card.getStoreId());
        tx.setTxNo(NoGenerator.next("TX"));
        tx.setTxType("TIMES_REFUND");
        tx.setAmount(BigDecimal.ZERO.setScale(2));
        tx.setGiftAmount(BigDecimal.ZERO.setScale(2));
        tx.setBalanceBefore(scale(card.getBalance()));
        tx.setBalanceAfter(scale(card.getBalance()));
        tx.setGiftBefore(scale(card.getGiftBalance()));
        tx.setGiftAfter(scale(card.getGiftBalance()));
        tx.setTimesChange(1);
        tx.setTimesBefore(timesBefore);
        tx.setTimesAfter(timesBefore + 1);
        tx.setOrderId(orderId);
        tx.setRelatedTxId(origin.getId());
        tx.setOperatorId(TenantContext.getUserId());
        tx.setIdempotentKey(idem);
        tx.setRemark(remark == null ? "订单退款返还次数" : remark);
        tx.setCreatedAt(TimeUtils.now());
        txMapper.insert(tx);
        return tx;
    }

    private Long parseItemId(String remark) {
        if (remark == null) {
            return null;
        }
        int idx = remark.indexOf("itemId=");
        if (idx < 0) {
            return null;
        }
        String s = remark.substring(idx + 7).trim();
        int end = 0;
        while (end < s.length() && Character.isDigit(s.charAt(end))) {
            end++;
        }
        if (end == 0) {
            return null;
        }
        try {
            return Long.parseLong(s.substring(0, end));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    // ======================== 积分 ========================

    @Transactional(rollbackFor = Exception.class)
    public MemPointsLog changePoints(Long customerId, int changeAmount, String bizType, Long orderId, String remark) {
        requireTenant();
        CrmCustomer customer = requireCustomer(customerId);
        if (changeAmount == 0) {
            throw new BizException(400, "积分变动值不能为 0");
        }
        int before = customer.getPoints() == null ? 0 : customer.getPoints();
        int after = before + changeAmount;
        if (after < 0) {
            throw new BizException(400, "客户积分不足，当前积分 " + before);
        }
        customer.setPoints(after);
        customerMapper.updateById(customer);

        MemPointsLog log = new MemPointsLog();
        log.setTenantId(TenantContext.getTenantId());
        log.setCustomerId(customerId);
        log.setChangeAmount(changeAmount);
        log.setBeforePoints(before);
        log.setAfterPoints(after);
        log.setBizType(bizType);
        log.setOrderId(orderId);
        log.setOperatorId(TenantContext.getUserId());
        log.setRemark(remark);
        log.setCreatedAt(TimeUtils.now());
        pointsLogMapper.insert(log);
        return log;
    }

    @Transactional(rollbackFor = Exception.class)
    public MemPointsLog adjustPoints(Long customerId, PointsAdjustRequest req) {
        return changePoints(customerId, req.getChangeAmount(), req.getBizType(), null, req.getRemark());
    }

    public PageResult<MemPointsLog> pointsLogPage(Long customerId, long page, long size) {
        LambdaQueryWrapper<MemPointsLog> qw = new LambdaQueryWrapper<MemPointsLog>()
                .eq(customerId != null, MemPointsLog::getCustomerId, customerId)
                .orderByDesc(MemPointsLog::getId);
        Page<MemPointsLog> result = pointsLogMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    // ======================== 会员等级计算 ========================

    public MemLevel findLevelById(Long levelId) {
        return levelId == null ? null : levelMapper.selectById(levelId);
    }

    /**
     * 根据累计消费金额匹配最近可升级的等级；若无匹配则返回 null
     */
    public MemLevel matchUpgradeLevel(BigDecimal totalConsumeAmount) {
        if (totalConsumeAmount == null) {
            return null;
        }
        List<MemLevel> levels = levelMapper.selectList(new LambdaQueryWrapper<MemLevel>()
                .eq(MemLevel::getStatus, 1)
                .orderByDesc(MemLevel::getUpgradeThreshold));
        for (MemLevel level : levels) {
            if (level.getUpgradeThreshold() != null && totalConsumeAmount.compareTo(level.getUpgradeThreshold()) >= 0) {
                return level;
            }
        }
        return null;
    }

    /**
     * 卡券到期自动置为过期（定时任务调用）
     */
    @Transactional(rollbackFor = Exception.class)
    public int expireCards(Long tenantId) {
        return TenantContext.runAsTenant(tenantId, () -> {
            OffsetDateTime now = TimeUtils.now();
            List<MemCard> cards = cardMapper.selectList(new LambdaQueryWrapper<MemCard>()
                    .eq(MemCard::getStatus, "ACTIVE")
                    .isNotNull(MemCard::getExpireAt)
                    .lt(MemCard::getExpireAt, now));
            for (MemCard card : cards) {
                card.setStatus("EXPIRED");
                cardMapper.updateById(card);
            }
            if (!cards.isEmpty()) {
                recalcAllCustomerBalances(cards.stream().map(MemCard::getCustomerId).collect(Collectors.toSet()));
            }
            return cards.size();
        });
    }

    private void recalcAllCustomerBalances(Set<Long> customerIds) {
        for (Long cid : customerIds) {
            recalcCustomerBalance(cid);
        }
    }
}
