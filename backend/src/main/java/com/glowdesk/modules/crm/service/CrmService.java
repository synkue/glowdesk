package com.glowdesk.modules.crm.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.NoGenerator;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.appointment.entity.AppAppointment;
import com.glowdesk.modules.appointment.mapper.AppAppointmentMapper;
import com.glowdesk.modules.crm.dto.CustomerSaveRequest;
import com.glowdesk.modules.crm.dto.FollowUpRequest;
import com.glowdesk.modules.crm.dto.TagSaveRequest;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.entity.CrmCustomerTag;
import com.glowdesk.modules.crm.entity.CrmCustomerTagRel;
import com.glowdesk.modules.crm.entity.CrmFollowUp;
import com.glowdesk.modules.crm.entity.CrmVisitTask;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.crm.mapper.CrmCustomerTagMapper;
import com.glowdesk.modules.crm.mapper.CrmCustomerTagRelMapper;
import com.glowdesk.modules.crm.mapper.CrmFollowUpMapper;
import com.glowdesk.modules.crm.mapper.CrmVisitTaskMapper;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.mapper.EmpEmployeeMapper;
import com.glowdesk.modules.member.entity.MemCard;
import com.glowdesk.modules.member.entity.MemLevel;
import com.glowdesk.modules.member.entity.MemPointsLog;
import com.glowdesk.modules.member.mapper.MemCardMapper;
import com.glowdesk.modules.member.mapper.MemLevelMapper;
import com.glowdesk.modules.member.mapper.MemPointsLogMapper;
import com.glowdesk.modules.order.entity.OrdOrder;
import com.glowdesk.modules.order.mapper.OrdOrderMapper;
import com.glowdesk.modules.system.service.SystemConfigService;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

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
public class CrmService {

    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerTagMapper tagMapper;
    private final CrmCustomerTagRelMapper tagRelMapper;
    private final CrmFollowUpMapper followUpMapper;
    private final CrmVisitTaskMapper visitTaskMapper;
    private final MemLevelMapper levelMapper;
    private final MemCardMapper cardMapper;
    private final MemPointsLogMapper pointsLogMapper;
    private final OrdOrderMapper orderMapper;
    private final AppAppointmentMapper appointmentMapper;
    private final EmpEmployeeMapper employeeMapper;
    private final TenStoreMapper storeMapper;
    private final SystemConfigService configService;

    // ==================== 客户档案 ====================

    public PageResult<Map<String, Object>> customerPage(String keyword, Long storeId, Long advisorId, Long levelId,
                                                        String source, Integer status, Long tagId, long page, long size) {
        LambdaQueryWrapper<CrmCustomer> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(CrmCustomer::getName, keyword).or().like(CrmCustomer::getPhone, keyword)
                    .or().like(CrmCustomer::getCustomerNo, keyword));
        }
        Long effectiveStoreId = effectiveStoreId(storeId);
        wrapper.eq(effectiveStoreId != null, CrmCustomer::getStoreId, effectiveStoreId);
        if (advisorId != null) {
            wrapper.eq(CrmCustomer::getAdvisorId, advisorId);
        } else if ("OWN".equals(TenantContext.getDataScope()) && TenantContext.getEmployeeId() != null) {
            wrapper.eq(CrmCustomer::getAdvisorId, TenantContext.getEmployeeId());
        }
        wrapper.eq(levelId != null, CrmCustomer::getLevelId, levelId);
        wrapper.eq(StringUtils.hasText(source), CrmCustomer::getSource, source);
        wrapper.eq(status != null, CrmCustomer::getStatus, status);
        if (tagId != null) {
            List<Long> customerIds = tagRelMapper.selectList(new LambdaQueryWrapper<CrmCustomerTagRel>()
                            .eq(CrmCustomerTagRel::getTagId, tagId)).stream()
                    .map(CrmCustomerTagRel::getCustomerId).toList();
            if (customerIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, page, size, 0);
            }
            wrapper.in(CrmCustomer::getId, customerIds);
        }
        wrapper.orderByDesc(CrmCustomer::getCreatedAt);
        Page<CrmCustomer> result = customerMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return new PageResult<>(enrichCustomers(result.getRecords()), result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    @Transactional
    public Map<String, Object> createCustomer(CustomerSaveRequest req) {
        long phoneExists = customerMapper.selectCount(new LambdaQueryWrapper<CrmCustomer>().eq(CrmCustomer::getPhone, req.getPhone()));
        if (phoneExists > 0) {
            throw BizException.conflict("该手机号已存在客户档案，请勿重复建档");
        }
        Long storeId = req.getStoreId() != null ? req.getStoreId() : TenantContext.getStoreId();
        if (storeId == null) {
            storeId = storeMapper.selectList(new LambdaQueryWrapper<TenStore>().orderByAsc(TenStore::getId)).stream()
                    .findFirst().map(TenStore::getId).orElse(null);
        } else if (storeMapper.selectById(storeId) == null) {
            throw BizException.badRequest("所属门店不存在");
        }
        Long advisorId = req.getAdvisorId();
        if ("OWN".equals(TenantContext.getDataScope()) && TenantContext.getEmployeeId() != null) {
            advisorId = TenantContext.getEmployeeId();
        }
        if (advisorId != null && employeeMapper.selectById(advisorId) == null) {
            throw BizException.badRequest("负责员工不存在");
        }
        CrmCustomer customer = new CrmCustomer();
        customer.setTenantId(TenantContext.getTenantId());
        customer.setStoreId(storeId);
        customer.setCustomerNo(NoGenerator.next("C"));
        customer.setName(req.getName().trim());
        customer.setPhone(req.getPhone().trim());
        customer.setGender(StringUtils.hasText(req.getGender()) ? req.getGender() : "UNKNOWN");
        customer.setBirthday(req.getBirthday());
        customer.setSource(StringUtils.hasText(req.getSource()) ? req.getSource() : "WALK_IN");
        customer.setAdvisorId(advisorId);
        customer.setLevelId(resolveLevelId(req.getLevelId()));
        customer.setRemark(req.getRemark());
        customer.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        customer.setRegisterAt(TimeUtils.now());
        customer.setTotalConsumeAmount(java.math.BigDecimal.ZERO);
        customer.setTotalConsumeCount(0);
        customer.setPoints(0);
        customer.setBalance(java.math.BigDecimal.ZERO);
        customerMapper.insert(customer);
        saveTags(customer.getId(), req.getTagIds());
        return enrichCustomers(List.of(customer)).get(0);
    }

    @Transactional
    public Map<String, Object> updateCustomer(Long id, CustomerSaveRequest req) {
        CrmCustomer customer = requireCustomer(id);
        assertCustomerEditable(customer);
        if (!customer.getPhone().equals(req.getPhone())) {
            long phoneExists = customerMapper.selectCount(new LambdaQueryWrapper<CrmCustomer>()
                    .eq(CrmCustomer::getPhone, req.getPhone()).ne(CrmCustomer::getId, id));
            if (phoneExists > 0) {
                throw BizException.conflict("该手机号已存在客户档案");
            }
        }
        if (req.getStoreId() != null && storeMapper.selectById(req.getStoreId()) == null) {
            throw BizException.badRequest("所属门店不存在");
        }
        if (req.getAdvisorId() != null && employeeMapper.selectById(req.getAdvisorId()) == null) {
            throw BizException.badRequest("负责员工不存在");
        }
        customer.setName(req.getName().trim());
        customer.setPhone(req.getPhone().trim());
        customer.setGender(StringUtils.hasText(req.getGender()) ? req.getGender() : customer.getGender());
        customer.setBirthday(req.getBirthday());
        customer.setSource(StringUtils.hasText(req.getSource()) ? req.getSource() : customer.getSource());
        if (req.getStoreId() != null) {
            customer.setStoreId(req.getStoreId());
        }
        if (req.getAdvisorId() != null) {
            customer.setAdvisorId(req.getAdvisorId());
        }
        if (req.getLevelId() != null) {
            customer.setLevelId(resolveLevelId(req.getLevelId()));
        }
        customer.setRemark(req.getRemark());
        if (req.getStatus() != null) {
            customer.setStatus(req.getStatus());
        }
        customerMapper.updateById(customer);
        if (req.getTagIds() != null) {
            tagRelMapper.delete(new LambdaQueryWrapper<CrmCustomerTagRel>().eq(CrmCustomerTagRel::getCustomerId, id));
            saveTags(id, req.getTagIds());
        }
        return enrichCustomers(List.of(customer)).get(0);
    }

    @Transactional
    public void deleteCustomer(Long id) {
        CrmCustomer customer = requireCustomer(id);
        assertCustomerEditable(customer);
        customerMapper.deleteById(id);
    }

    public Map<String, Object> customerDetail(Long id) {
        CrmCustomer customer = requireCustomer(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("customer", enrichCustomers(List.of(customer)).get(0));
        result.put("cards", cardMapper.selectList(new LambdaQueryWrapper<MemCard>()
                .eq(MemCard::getCustomerId, id).orderByDesc(MemCard::getCreatedAt)));
        result.put("orders", orderMapper.selectList(new LambdaQueryWrapper<OrdOrder>()
                .eq(OrdOrder::getCustomerId, id).orderByDesc(OrdOrder::getCreatedAt).last("LIMIT 20")));
        result.put("appointments", appointmentMapper.selectList(new LambdaQueryWrapper<AppAppointment>()
                .eq(AppAppointment::getCustomerId, id).orderByDesc(AppAppointment::getAppointDate).last("LIMIT 20")));
        List<CrmFollowUp> followUps = followUpMapper.selectList(new LambdaQueryWrapper<CrmFollowUp>()
                .eq(CrmFollowUp::getCustomerId, id).orderByDesc(CrmFollowUp::getCreatedAt).last("LIMIT 20"));
        result.put("followUps", enrichFollowUps(followUps));
        result.put("pointsLogs", pointsLogMapper.selectList(new LambdaQueryWrapper<MemPointsLog>()
                .eq(MemPointsLog::getCustomerId, id).orderByDesc(MemPointsLog::getCreatedAt).last("LIMIT 20")));
        result.put("visitTasks", visitTaskMapper.selectList(new LambdaQueryWrapper<CrmVisitTask>()
                .eq(CrmVisitTask::getCustomerId, id).eq(CrmVisitTask::getStatus, "PENDING")
                .orderByAsc(CrmVisitTask::getDueDate).last("LIMIT 10")));
        return result;
    }

    // ==================== 客户标签 ====================

    public List<CrmCustomerTag> tags() {
        return tagMapper.selectList(new LambdaQueryWrapper<CrmCustomerTag>().orderByAsc(CrmCustomerTag::getId));
    }

    @Transactional
    public CrmCustomerTag createTag(TagSaveRequest req) {
        long exists = tagMapper.selectCount(new LambdaQueryWrapper<CrmCustomerTag>().eq(CrmCustomerTag::getTagName, req.getTagName().trim()));
        if (exists > 0) {
            throw BizException.conflict("标签名称已存在");
        }
        CrmCustomerTag tag = new CrmCustomerTag();
        tag.setTenantId(TenantContext.getTenantId());
        tag.setTagName(req.getTagName().trim());
        tag.setColor(StringUtils.hasText(req.getColor()) ? req.getColor() : "#7c6cf0");
        tag.setCreatedAt(TimeUtils.now());
        tagMapper.insert(tag);
        return tag;
    }

    @Transactional
    public void deleteTag(Long id) {
        if (tagMapper.selectById(id) == null) {
            throw BizException.notFound("标签不存在");
        }
        tagRelMapper.delete(new LambdaQueryWrapper<CrmCustomerTagRel>().eq(CrmCustomerTagRel::getTagId, id));
        tagMapper.deleteById(id);
    }

    private void saveTags(Long customerId, List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        List<CrmCustomerTag> tags = tagMapper.selectBatchIds(tagIds);
        Set<Long> valid = tags.stream().map(CrmCustomerTag::getId).collect(Collectors.toSet());
        for (Long tagId : tagIds) {
            if (valid.contains(tagId)) {
                CrmCustomerTagRel rel = new CrmCustomerTagRel();
                rel.setTenantId(TenantContext.getTenantId());
                rel.setCustomerId(customerId);
                rel.setTagId(tagId);
                tagRelMapper.insert(rel);
            }
        }
    }

    // ==================== 跟进与回访 ====================

    public PageResult<Map<String, Object>> followUpPage(Long customerId, String followType, String keyword, long page, long size) {
        LambdaQueryWrapper<CrmFollowUp> wrapper = new LambdaQueryWrapper<CrmFollowUp>()
                .eq(customerId != null, CrmFollowUp::getCustomerId, customerId)
                .eq(StringUtils.hasText(followType), CrmFollowUp::getFollowType, followType);
        if (StringUtils.hasText(keyword)) {
            List<Long> customerIds = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                            .like(CrmCustomer::getName, keyword).or().like(CrmCustomer::getPhone, keyword))
                    .stream().map(CrmCustomer::getId).toList();
            if (customerIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, page, size, 0);
            }
            wrapper.in(CrmFollowUp::getCustomerId, customerIds);
        }
        wrapper.orderByDesc(CrmFollowUp::getCreatedAt);
        Page<CrmFollowUp> result = followUpMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return new PageResult<>(enrichFollowUps(result.getRecords()), result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    @Transactional
    public Map<String, Object> addFollowUp(Long customerId, FollowUpRequest req) {
        CrmCustomer customer = requireCustomer(customerId);
        CrmFollowUp followUp = new CrmFollowUp();
        followUp.setTenantId(TenantContext.getTenantId());
        followUp.setStoreId(customer.getStoreId());
        followUp.setCustomerId(customerId);
        followUp.setEmployeeId(TenantContext.getEmployeeId());
        followUp.setFollowType(StringUtils.hasText(req.getFollowType()) ? req.getFollowType() : "PHONE");
        followUp.setContent(req.getContent());
        followUp.setResult(req.getResult());
        followUp.setNextFollowAt(req.getNextFollowAt());
        followUp.setTaskId(req.getTaskId());
        followUp.setCreatedAt(TimeUtils.now());
        followUpMapper.insert(followUp);
        if (req.getTaskId() != null) {
            CrmVisitTask task = visitTaskMapper.selectById(req.getTaskId());
            if (task != null && "PENDING".equals(task.getStatus())) {
                task.setStatus("DONE");
                task.setCompletedAt(TimeUtils.now());
                task.setResult(StringUtils.hasText(req.getResult()) ? req.getResult() : "已回访");
                task.setFollowUpId(followUp.getId());
                visitTaskMapper.updateById(task);
            }
        }
        if (req.getNextFollowAt() != null) {
            CrmVisitTask next = new CrmVisitTask();
            next.setTenantId(TenantContext.getTenantId());
            next.setStoreId(customer.getStoreId());
            next.setCustomerId(customerId);
            next.setTaskType("AFTER_SERVICE");
            next.setDueDate(req.getNextFollowAt().atZoneSameInstant(TimeUtils.ZONE).toLocalDate());
            next.setStatus("PENDING");
            next.setAssigneeId(customer.getAdvisorId());
            visitTaskMapper.insert(next);
        }
        return enrichFollowUps(List.of(followUp)).get(0);
    }

    public PageResult<Map<String, Object>> visitTaskPage(String status, String taskType, String keyword, long page, long size) {
        LambdaQueryWrapper<CrmVisitTask> wrapper = new LambdaQueryWrapper<CrmVisitTask>()
                .eq(StringUtils.hasText(status), CrmVisitTask::getStatus, status)
                .eq(StringUtils.hasText(taskType), CrmVisitTask::getTaskType, taskType);
        Long ctxStore = TenantContext.getStoreId();
        wrapper.eq(ctxStore != null, CrmVisitTask::getStoreId, ctxStore);
        if ("OWN".equals(TenantContext.getDataScope()) && TenantContext.getEmployeeId() != null) {
            wrapper.and(w -> w.eq(CrmVisitTask::getAssigneeId, TenantContext.getEmployeeId()).or().isNull(CrmVisitTask::getAssigneeId));
        }
        if (StringUtils.hasText(keyword)) {
            List<Long> customerIds = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                            .like(CrmCustomer::getName, keyword).or().like(CrmCustomer::getPhone, keyword))
                    .stream().map(CrmCustomer::getId).toList();
            if (customerIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, page, size, 0);
            }
            wrapper.in(CrmVisitTask::getCustomerId, customerIds);
        }
        wrapper.orderByAsc(CrmVisitTask::getStatus).orderByAsc(CrmVisitTask::getDueDate);
        Page<CrmVisitTask> result = visitTaskMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return new PageResult<>(enrichTasks(result.getRecords()), result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    @Transactional
    public Map<String, Object> completeTask(Long taskId, FollowUpRequest req) {
        CrmVisitTask task = visitTaskMapper.selectById(taskId);
        if (task == null) {
            throw BizException.notFound("回访任务不存在");
        }
        if (!"PENDING".equals(task.getStatus())) {
            throw BizException.badRequest("该回访任务已完成或已取消");
        }
        CrmCustomer customer = requireCustomer(task.getCustomerId());
        CrmFollowUp followUp = new CrmFollowUp();
        followUp.setTenantId(TenantContext.getTenantId());
        followUp.setStoreId(task.getStoreId());
        followUp.setCustomerId(customer.getId());
        followUp.setEmployeeId(TenantContext.getEmployeeId());
        followUp.setFollowType(StringUtils.hasText(req.getFollowType()) ? req.getFollowType() : "PHONE");
        followUp.setContent(req.getContent());
        followUp.setResult(req.getResult());
        followUp.setNextFollowAt(req.getNextFollowAt());
        followUp.setTaskId(taskId);
        followUp.setCreatedAt(TimeUtils.now());
        followUpMapper.insert(followUp);
        task.setStatus("DONE");
        task.setCompletedAt(TimeUtils.now());
        String result = StringUtils.hasText(req.getResult()) ? req.getResult() : "已回访";
        task.setResult(result.length() > 250 ? result.substring(0, 250) : result);
        task.setFollowUpId(followUp.getId());
        visitTaskMapper.updateById(task);
        return enrichFollowUp(followUp);
    }

    @Transactional
    public void cancelTask(Long taskId) {
        CrmVisitTask task = visitTaskMapper.selectById(taskId);
        if (task == null) {
            throw BizException.notFound("回访任务不存在");
        }
        if (!"PENDING".equals(task.getStatus())) {
            throw BizException.badRequest("仅待处理任务可以取消");
        }
        task.setStatus("CANCELLED");
        task.setCompletedAt(TimeUtils.now());
        task.setResult("已取消");
        visitTaskMapper.updateById(task);
    }

    /**
     * 生成回访任务：生日提醒、沉睡客户唤醒、会员卡到期提醒（幂等去重）
     */
    @Transactional
    public Map<String, Object> generateTasks() {
        int birthday = 0;
        int sleeping = 0;
        int cardExpire = 0;
        var today = TimeUtils.today();
        var now = TimeUtils.now();

        // 1. 生日回访：未来 7 天内生日
        for (int offset = 0; offset <= 7; offset++) {
            var day = today.plusDays(offset);
            List<CrmCustomer> customers = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                    .eq(CrmCustomer::getStatus, 1)
                    .apply("EXTRACT(MONTH FROM birthday) = {0} AND EXTRACT(DAY FROM birthday) = {1}", day.getMonthValue(), day.getDayOfMonth()));
            for (CrmCustomer c : customers) {
                long exists = visitTaskMapper.selectCount(new LambdaQueryWrapper<CrmVisitTask>()
                        .eq(CrmVisitTask::getCustomerId, c.getId()).eq(CrmVisitTask::getTaskType, "BIRTHDAY")
                        .eq(CrmVisitTask::getDueDate, day));
                if (exists == 0) {
                    insertTask(c, "BIRTHDAY", day, c.getAdvisorId());
                    birthday++;
                }
            }
        }

        // 2. 沉睡客户唤醒
        int sleepDays = configService.getInt("customer.sleep_days", 60);
        OffsetDateTime cutoff = now.minusDays(sleepDays);
        List<CrmCustomer> sleepingCustomers = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                .eq(CrmCustomer::getStatus, 1)
                .isNotNull(CrmCustomer::getLastConsumeAt)
                .lt(CrmCustomer::getLastConsumeAt, cutoff));
        for (CrmCustomer c : sleepingCustomers) {
            long exists = visitTaskMapper.selectCount(new LambdaQueryWrapper<CrmVisitTask>()
                    .eq(CrmVisitTask::getCustomerId, c.getId()).eq(CrmVisitTask::getTaskType, "SLEEPING")
                    .eq(CrmVisitTask::getStatus, "PENDING"));
            if (exists == 0) {
                insertTask(c, "SLEEPING", today, c.getAdvisorId());
                sleeping++;
            }
        }

        // 3. 会员卡到期提醒（30 天内到期）
        List<MemCard> expiring = cardMapper.selectList(new LambdaQueryWrapper<MemCard>()
                .eq(MemCard::getStatus, "ACTIVE")
                .isNotNull(MemCard::getExpireAt)
                .between(MemCard::getExpireAt, now, now.plusDays(30)));
        for (MemCard card : expiring) {
            long exists = visitTaskMapper.selectCount(new LambdaQueryWrapper<CrmVisitTask>()
                    .eq(CrmVisitTask::getCardId, card.getId()).eq(CrmVisitTask::getTaskType, "CARD_EXPIRE")
                    .eq(CrmVisitTask::getStatus, "PENDING"));
            if (exists == 0) {
                CrmCustomer customer = customerMapper.selectById(card.getCustomerId());
                if (customer != null) {
                    insertTaskForCard(customer, card, today);
                    cardExpire++;
                }
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("birthday", birthday);
        result.put("sleeping", sleeping);
        result.put("cardExpire", cardExpire);
        return result;
    }

    private void insertTask(CrmCustomer customer, String type, java.time.LocalDate dueDate, Long assigneeId) {
        CrmVisitTask task = new CrmVisitTask();
        task.setTenantId(customer.getTenantId());
        task.setStoreId(customer.getStoreId());
        task.setCustomerId(customer.getId());
        task.setTaskType(type);
        task.setDueDate(dueDate);
        task.setStatus("PENDING");
        task.setAssigneeId(assigneeId);
        visitTaskMapper.insert(task);
    }

    private void insertTaskForCard(CrmCustomer customer, MemCard card, java.time.LocalDate dueDate) {
        CrmVisitTask task = new CrmVisitTask();
        task.setTenantId(customer.getTenantId());
        task.setStoreId(customer.getStoreId());
        task.setCustomerId(customer.getId());
        task.setTaskType("CARD_EXPIRE");
        task.setDueDate(dueDate);
        task.setStatus("PENDING");
        task.setAssigneeId(customer.getAdvisorId());
        task.setCardId(card.getId());
        visitTaskMapper.insert(task);
    }

    /**
     * 服务完成后自动生成回访任务（订单收银成功时调用）
     */
    @Transactional
    public void createAfterServiceTask(Long customerId, Long orderId, Long storeId, Long assigneeId) {
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null) {
            return;
        }
        CrmVisitTask task = new CrmVisitTask();
        task.setTenantId(customer.getTenantId());
        task.setStoreId(storeId);
        task.setCustomerId(customerId);
        task.setTaskType("AFTER_SERVICE");
        task.setDueDate(TimeUtils.today().plusDays(3));
        task.setStatus("PENDING");
        task.setAssigneeId(assigneeId != null ? assigneeId : customer.getAdvisorId());
        task.setOrderId(orderId);
        visitTaskMapper.insert(task);
    }

    // ==================== 内部辅助 ====================

    private CrmCustomer requireCustomer(Long id) {
        CrmCustomer customer = customerMapper.selectById(id);
        if (customer == null) {
            throw BizException.notFound("客户不存在");
        }
        return customer;
    }

    private void assertCustomerEditable(CrmCustomer customer) {
        if (TenantContext.getStoreId() != null && !TenantContext.getStoreId().equals(customer.getStoreId())) {
            throw BizException.forbidden("无权操作其他门店的客户");
        }
        if ("OWN".equals(TenantContext.getDataScope()) && TenantContext.getEmployeeId() != null
                && !TenantContext.getEmployeeId().equals(customer.getAdvisorId())) {
            throw BizException.forbidden("只能维护分配给自己的客户");
        }
    }

    private Long resolveLevelId(Long levelId) {
        if (levelId != null) {
            if (levelMapper.selectById(levelId) == null) {
                throw BizException.badRequest("会员等级不存在");
            }
            return levelId;
        }
        return levelMapper.selectList(new LambdaQueryWrapper<MemLevel>().orderByAsc(MemLevel::getRank).last("LIMIT 1"))
                .stream().findFirst().map(MemLevel::getId).orElse(null);
    }

    private Long effectiveStoreId(Long requested) {
        Long ctx = TenantContext.getStoreId();
        return ctx != null ? ctx : requested;
    }

    private List<Map<String, Object>> enrichCustomers(List<CrmCustomer> customers) {
        if (customers.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> levelIds = customers.stream().map(CrmCustomer::getLevelId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> advisorIds = customers.stream().map(CrmCustomer::getAdvisorId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> storeIds = customers.stream().map(CrmCustomer::getStoreId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> customerIds = customers.stream().map(CrmCustomer::getId).collect(Collectors.toSet());
        Map<Long, MemLevel> levels = levelIds.isEmpty() ? new HashMap<>() : levelMapper.selectBatchIds(levelIds).stream().collect(Collectors.toMap(MemLevel::getId, l -> l));
        Map<Long, EmpEmployee> advisors = advisorIds.isEmpty() ? new HashMap<>() : employeeMapper.selectBatchIds(advisorIds).stream().collect(Collectors.toMap(EmpEmployee::getId, e -> e));
        Map<Long, TenStore> stores = storeIds.isEmpty() ? new HashMap<>() : storeMapper.selectBatchIds(storeIds).stream().collect(Collectors.toMap(TenStore::getId, s -> s));
        List<CrmCustomerTagRel> rels = tagRelMapper.selectList(new LambdaQueryWrapper<CrmCustomerTagRel>().in(CrmCustomerTagRel::getCustomerId, customerIds));
        Map<Long, CrmCustomerTag> tagMap = tagMapper.selectList(null).stream().collect(Collectors.toMap(CrmCustomerTag::getId, t -> t));
        Map<Long, List<Map<String, Object>>> tagsByCustomer = new HashMap<>();
        for (CrmCustomerTagRel rel : rels) {
            CrmCustomerTag tag = tagMap.get(rel.getTagId());
            if (tag != null) {
                Map<String, Object> tm = new LinkedHashMap<>();
                tm.put("id", tag.getId());
                tm.put("tagName", tag.getTagName());
                tm.put("color", tag.getColor());
                tagsByCustomer.computeIfAbsent(rel.getCustomerId(), k -> new ArrayList<>()).add(tm);
            }
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (CrmCustomer c : customers) {
            MemLevel level = levels.get(c.getLevelId());
            EmpEmployee advisor = advisors.get(c.getAdvisorId());
            TenStore store = stores.get(c.getStoreId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("customerNo", c.getCustomerNo());
            m.put("name", c.getName());
            m.put("phone", c.getPhone());
            m.put("gender", c.getGender());
            m.put("birthday", c.getBirthday());
            m.put("source", c.getSource());
            m.put("storeId", c.getStoreId());
            m.put("storeName", store == null ? null : store.getName());
            m.put("advisorId", c.getAdvisorId());
            m.put("advisorName", advisor == null ? null : advisor.getName());
            m.put("levelId", c.getLevelId());
            m.put("levelName", level == null ? null : level.getLevelName());
            m.put("levelColor", level == null ? null : level.getColor());
            m.put("levelDiscount", level == null ? 100 : level.getDiscount());
            m.put("tags", tagsByCustomer.getOrDefault(c.getId(), List.of()));
            m.put("remark", c.getRemark());
            m.put("status", c.getStatus());
            m.put("registerAt", c.getRegisterAt());
            m.put("lastConsumeAt", c.getLastConsumeAt());
            m.put("totalConsumeAmount", c.getTotalConsumeAmount());
            m.put("totalConsumeCount", c.getTotalConsumeCount());
            m.put("points", c.getPoints());
            m.put("balance", c.getBalance());
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> enrichFollowUps(List<CrmFollowUp> followUps) {
        if (followUps.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> customerIds = followUps.stream().map(CrmFollowUp::getCustomerId).collect(Collectors.toSet());
        Map<Long, CrmCustomer> customers = customerMapper.selectBatchIds(customerIds).stream().collect(Collectors.toMap(CrmCustomer::getId, c -> c));
        List<Map<String, Object>> list = new ArrayList<>();
        for (CrmFollowUp f : followUps) {
            list.add(enrichFollowUp(f, customers.get(f.getCustomerId())));
        }
        return list;
    }

    private Map<String, Object> enrichFollowUp(CrmFollowUp f) {
        CrmCustomer c = customerMapper.selectById(f.getCustomerId());
        return enrichFollowUp(f, c);
    }

    private Map<String, Object> enrichFollowUp(CrmFollowUp f, CrmCustomer c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", f.getId());
        m.put("customerId", f.getCustomerId());
        m.put("customerName", c == null ? null : c.getName());
        m.put("customerPhone", c == null ? null : c.getPhone());
        m.put("followType", f.getFollowType());
        m.put("content", f.getContent());
        m.put("result", f.getResult());
        m.put("nextFollowAt", f.getNextFollowAt());
        m.put("taskId", f.getTaskId());
        m.put("createdAt", f.getCreatedAt());
        return m;
    }

    private List<Map<String, Object>> enrichTasks(List<CrmVisitTask> tasks) {
        if (tasks.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> customerIds = tasks.stream().map(CrmVisitTask::getCustomerId).collect(Collectors.toSet());
        Map<Long, CrmCustomer> customers = customerMapper.selectBatchIds(customerIds).stream().collect(Collectors.toMap(CrmCustomer::getId, c -> c));
        List<Map<String, Object>> list = new ArrayList<>();
        for (CrmVisitTask t : tasks) {
            CrmCustomer c = customers.get(t.getCustomerId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("customerId", t.getCustomerId());
            m.put("customerName", c == null ? null : c.getName());
            m.put("customerPhone", c == null ? null : c.getPhone());
            m.put("taskType", t.getTaskType());
            m.put("dueDate", t.getDueDate());
            m.put("status", t.getStatus());
            m.put("assigneeId", t.getAssigneeId());
            m.put("orderId", t.getOrderId());
            m.put("cardId", t.getCardId());
            m.put("completedAt", t.getCompletedAt());
            m.put("result", t.getResult());
            m.put("followUpId", t.getFollowUpId());
            m.put("createdAt", t.getCreatedAt());
            list.add(m);
        }
        return list;
    }
}
