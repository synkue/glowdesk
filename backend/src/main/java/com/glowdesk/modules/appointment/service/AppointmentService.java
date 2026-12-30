package com.glowdesk.modules.appointment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.NoGenerator;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.appointment.dto.AppointmentSaveRequest;
import com.glowdesk.modules.appointment.entity.AppAppointment;
import com.glowdesk.modules.appointment.mapper.AppAppointmentMapper;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.entity.CrmVisitTask;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.crm.mapper.CrmVisitTaskMapper;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.mapper.EmpEmployeeMapper;
import com.glowdesk.modules.service.entity.SvcService;
import com.glowdesk.modules.service.mapper.SvcServiceMapper;
import com.glowdesk.modules.system.service.NotificationService;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
public class AppointmentService {

    private static final Set<String> ACTIVE_STATUSES = Set.of("PENDING", "CONFIRMED", "ARRIVED", "IN_SERVICE");
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "PENDING", Set.of("CONFIRMED", "CANCELLED"),
            "CONFIRMED", Set.of("ARRIVED", "CANCELLED", "NO_SHOW"),
            "ARRIVED", Set.of("IN_SERVICE"),
            "IN_SERVICE", Set.of("COMPLETED")
    );

    private final AppAppointmentMapper appointmentMapper;
    private final CrmCustomerMapper customerMapper;
    private final SvcServiceMapper serviceMapper;
    private final EmpEmployeeMapper employeeMapper;
    private final TenStoreMapper storeMapper;
    private final CrmVisitTaskMapper visitTaskMapper;
    private final NotificationService notificationService;

    @Transactional
    public Map<String, Object> create(AppointmentSaveRequest req) {
        CrmCustomer customer = customerMapper.selectById(req.getCustomerId());
        if (customer == null) {
            throw BizException.notFound("客户不存在");
        }
        SvcService service = serviceMapper.selectById(req.getServiceId());
        if (service == null || service.getStatus() == null || service.getStatus() != 1) {
            throw BizException.badRequest("服务项目不存在或已停用");
        }
        EmpEmployee employee = employeeMapper.selectById(req.getEmployeeId());
        if (employee == null || employee.getStatus() == null || employee.getStatus() != 1) {
            throw BizException.badRequest("服务员工不存在或已停用");
        }
        if (req.getAppointDate().isBefore(TimeUtils.today())) {
            throw BizException.badRequest("预约日期不能早于今天");
        }
        Long storeId = resolveStoreId(req.getStoreId(), employee.getStoreId(), customer.getStoreId());
        if (storeId == null || storeMapper.selectById(storeId) == null) {
            throw BizException.badRequest("请选择有效的预约门店");
        }
        LocalTime endTime = req.getStartTime().plusMinutes(service.getDurationMinutes());
        if (endTime.isAfter(LocalTime.of(23, 59))) {
            throw BizException.badRequest("预约结束时间超出营业日范围");
        }
        assertEmployeeAvailable(employee.getId(), req.getAppointDate(), req.getStartTime(), endTime, null);

        AppAppointment app = new AppAppointment();
        app.setTenantId(TenantContext.getTenantId());
        app.setStoreId(storeId);
        app.setAppointmentNo(NoGenerator.next("AP"));
        app.setCustomerId(customer.getId());
        app.setServiceId(service.getId());
        app.setEmployeeId(employee.getId());
        app.setAppointDate(req.getAppointDate());
        app.setStartTime(req.getStartTime());
        app.setEndTime(endTime);
        app.setStatus("PENDING");
        app.setSource(StringUtils.hasText(req.getSource()) ? req.getSource() : "STORE");
        app.setRemark(req.getRemark());
        app.setCreatedBy(TenantContext.getUserId());
        appointmentMapper.insert(app);

        notificationService.send(TenantContext.getTenantId(), null, "新预约提醒",
                "客户 " + customer.getName() + " 预约了「" + service.getName() + "」，时间 "
                        + req.getAppointDate() + " " + req.getStartTime() + "，服务员工：" + employee.getName(),
                "APPOINTMENT", "/appointments");
        return enrich(List.of(app)).get(0);
    }

    @Transactional
    public Map<String, Object> update(Long id, AppointmentSaveRequest req) {
        AppAppointment app = requireAppointment(id);
        if (!Set.of("PENDING", "CONFIRMED").contains(app.getStatus())) {
            throw BizException.badRequest("当前预约状态不允许修改，请取消后重新预约");
        }
        assertStoreAccess(app);
        CrmCustomer customer = customerMapper.selectById(req.getCustomerId());
        if (customer == null) {
            throw BizException.notFound("客户不存在");
        }
        SvcService service = serviceMapper.selectById(req.getServiceId());
        if (service == null) {
            throw BizException.badRequest("服务项目不存在");
        }
        EmpEmployee employee = employeeMapper.selectById(req.getEmployeeId());
        if (employee == null) {
            throw BizException.badRequest("服务员工不存在");
        }
        if (req.getAppointDate().isBefore(TimeUtils.today())) {
            throw BizException.badRequest("预约日期不能早于今天");
        }
        LocalTime endTime = req.getStartTime().plusMinutes(service.getDurationMinutes());
        assertEmployeeAvailable(employee.getId(), req.getAppointDate(), req.getStartTime(), endTime, id);
        Long storeId = req.getStoreId() != null ? req.getStoreId() : app.getStoreId();
        app.setStoreId(storeId);
        app.setCustomerId(customer.getId());
        app.setServiceId(service.getId());
        app.setEmployeeId(employee.getId());
        app.setAppointDate(req.getAppointDate());
        app.setStartTime(req.getStartTime());
        app.setEndTime(endTime);
        app.setRemark(req.getRemark());
        appointmentMapper.updateById(app);
        return enrich(List.of(app)).get(0);
    }

    @Transactional
    public Map<String, Object> changeStatus(Long id, String targetStatus, String reason) {
        AppAppointment app = requireAppointment(id);
        assertStoreAccess(app);
        assertEmployeeScope(app);
        String current = app.getStatus();
        Set<String> allowed = TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(targetStatus)) {
            throw BizException.badRequest("预约状态不能从 " + current + " 变更为 " + targetStatus);
        }
        OffsetDateTime now = TimeUtils.now();
        switch (targetStatus) {
            case "CONFIRMED" -> app.setConfirmedAt(now);
            case "ARRIVED" -> app.setArrivedAt(now);
            case "IN_SERVICE" -> app.setStartedAt(now);
            case "COMPLETED" -> app.setCompletedAt(now);
            case "CANCELLED" -> {
                app.setCancelledAt(now);
                app.setCancelReason(reason);
            }
            case "NO_SHOW" -> createNoShowTask(app);
            default -> {
            }
        }
        app.setStatus(targetStatus);
        appointmentMapper.updateById(app);
        return enrich(List.of(app)).get(0);
    }

    @Transactional
    public void completeByOrder(Long appointmentId, Long orderId) {
        if (appointmentId == null) {
            return;
        }
        AppAppointment app = appointmentMapper.selectById(appointmentId);
        if (app == null) {
            return;
        }
        if (Set.of("ARRIVED", "IN_SERVICE").contains(app.getStatus())) {
            app.setStatus("COMPLETED");
            app.setCompletedAt(TimeUtils.now());
        }
        if (app.getOrderId() == null) {
            app.setOrderId(orderId);
        }
        appointmentMapper.updateById(app);
    }

    @Transactional
    public void setOrder(Long appointmentId, Long orderId) {
        if (appointmentId == null) {
            return;
        }
        AppAppointment app = appointmentMapper.selectById(appointmentId);
        if (app != null && app.getOrderId() == null) {
            app.setOrderId(orderId);
            appointmentMapper.updateById(app);
        }
    }

    public PageResult<Map<String, Object>> page(LocalDate date, LocalDate dateFrom, LocalDate dateTo, Long storeId,
                                                Long employeeId, Long customerId, String status, String keyword,
                                                long page, long size) {
        LambdaQueryWrapper<AppAppointment> wrapper = new LambdaQueryWrapper<>();
        if (date != null) {
            wrapper.eq(AppAppointment::getAppointDate, date);
        }
        if (dateFrom != null) {
            wrapper.ge(AppAppointment::getAppointDate, dateFrom);
        }
        if (dateTo != null) {
            wrapper.le(AppAppointment::getAppointDate, dateTo);
        }
        Long effectiveStoreId = effectiveStoreId(storeId);
        wrapper.eq(effectiveStoreId != null, AppAppointment::getStoreId, effectiveStoreId);
        if (employeeId != null) {
            wrapper.eq(AppAppointment::getEmployeeId, employeeId);
        } else if ("OWN".equals(TenantContext.getDataScope()) && TenantContext.getEmployeeId() != null) {
            wrapper.eq(AppAppointment::getEmployeeId, TenantContext.getEmployeeId());
        }
        wrapper.eq(customerId != null, AppAppointment::getCustomerId, customerId);
        wrapper.eq(StringUtils.hasText(status), AppAppointment::getStatus, status);
        if (StringUtils.hasText(keyword)) {
            List<Long> customerIds = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                            .like(CrmCustomer::getName, keyword).or().like(CrmCustomer::getPhone, keyword))
                    .stream().map(CrmCustomer::getId).toList();
            wrapper.and(w -> {
                w.like(AppAppointment::getAppointmentNo, keyword);
                if (!customerIds.isEmpty()) {
                    w.or().in(AppAppointment::getCustomerId, customerIds);
                }
            });
        }
        wrapper.orderByDesc(AppAppointment::getAppointDate).orderByDesc(AppAppointment::getStartTime);
        Page<AppAppointment> result = appointmentMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        List<Map<String, Object>> records = enrich(result.getRecords());
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    public Map<String, Object> detail(Long id) {
        return enrich(List.of(requireAppointment(id))).get(0);
    }

    public Map<String, Object> calendar(LocalDate date, Long storeId, Long employeeId) {
        LocalDate d = date == null ? TimeUtils.today() : date;
        Long store = storeId != null ? storeId : TenantContext.getStoreId();
        if (store == null) {
            store = storeMapper.selectList(new LambdaQueryWrapper<TenStore>().orderByAsc(TenStore::getId)).stream()
                    .findFirst().map(TenStore::getId).orElse(null);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", d);
        result.put("storeId", store);
        if (store == null) {
            result.put("employees", List.of());
            return result;
        }
        List<EmpEmployee> employees = employeeMapper.selectList(new LambdaQueryWrapper<EmpEmployee>()
                .eq(EmpEmployee::getStoreId, store).eq(EmpEmployee::getStatus, 1)
                .eq(employeeId != null, EmpEmployee::getId, employeeId)
                .orderByAsc(EmpEmployee::getId));
        List<AppAppointment> apps = appointmentMapper.selectList(new LambdaQueryWrapper<AppAppointment>()
                .eq(AppAppointment::getStoreId, store).eq(AppAppointment::getAppointDate, d)
                .eq(employeeId != null, AppAppointment::getEmployeeId, employeeId)
                .orderByAsc(AppAppointment::getStartTime));
        List<Map<String, Object>> enriched = enrich(apps);
        Map<Long, List<Map<String, Object>>> byEmp = new HashMap<>();
        for (Map<String, Object> m : enriched) {
            byEmp.computeIfAbsent((Long) m.get("employeeId"), k -> new ArrayList<>()).add(m);
        }
        List<Map<String, Object>> empList = new ArrayList<>();
        for (EmpEmployee e : employees) {
            Map<String, Object> em = new LinkedHashMap<>();
            em.put("id", e.getId());
            em.put("name", e.getName());
            em.put("position", e.getPosition());
            em.put("level", e.getLevel());
            em.put("avatar", e.getAvatar());
            em.put("appointments", byEmp.getOrDefault(e.getId(), List.of()));
            empList.add(em);
        }
        result.put("employees", empList);
        result.put("total", apps.size());
        return result;
    }

    private void assertEmployeeAvailable(Long employeeId, LocalDate date, LocalTime start, LocalTime end, Long excludeId) {
        long conflicts = appointmentMapper.selectCount(new LambdaQueryWrapper<AppAppointment>()
                .eq(AppAppointment::getEmployeeId, employeeId)
                .eq(AppAppointment::getAppointDate, date)
                .in(AppAppointment::getStatus, ACTIVE_STATUSES)
                .lt(AppAppointment::getStartTime, end)
                .gt(AppAppointment::getEndTime, start)
                .ne(excludeId != null, AppAppointment::getId, excludeId));
        if (conflicts > 0) {
            throw BizException.conflict("该员工在 " + date + " " + start + " - " + end + " 时间段已有预约，请更换时间或员工");
        }
    }

    private void createNoShowTask(AppAppointment app) {
        CrmCustomer customer = customerMapper.selectById(app.getCustomerId());
        if (customer == null) {
            return;
        }
        CrmVisitTask task = new CrmVisitTask();
        task.setTenantId(app.getTenantId());
        task.setStoreId(app.getStoreId());
        task.setCustomerId(app.getCustomerId());
        task.setTaskType("NO_SHOW");
        task.setDueDate(TimeUtils.today());
        task.setStatus("PENDING");
        task.setAssigneeId(customer.getAdvisorId());
        task.setOrderId(app.getOrderId());
        visitTaskMapper.insert(task);
    }

    private void assertStoreAccess(AppAppointment app) {
        Long ctxStore = TenantContext.getStoreId();
        if (ctxStore != null && !ctxStore.equals(app.getStoreId())) {
            throw BizException.forbidden("无权操作其他门店的预约");
        }
    }

    private void assertEmployeeScope(AppAppointment app) {
        if ("OWN".equals(TenantContext.getDataScope()) && TenantContext.getEmployeeId() != null
                && !TenantContext.getEmployeeId().equals(app.getEmployeeId())) {
            throw BizException.forbidden("只能操作分配给自己的预约");
        }
    }

    private AppAppointment requireAppointment(Long id) {
        AppAppointment app = appointmentMapper.selectById(id);
        if (app == null) {
            throw BizException.notFound("预约不存在");
        }
        return app;
    }

    private Long effectiveStoreId(Long requested) {
        Long ctx = TenantContext.getStoreId();
        return ctx != null ? ctx : requested;
    }

    private Long resolveStoreId(Long requested, Long employeeStore, Long customerStore) {
        Long ctx = TenantContext.getStoreId();
        if (ctx != null) {
            return ctx;
        }
        if (requested != null) {
            return requested;
        }
        return employeeStore != null ? employeeStore : customerStore;
    }

    private List<Map<String, Object>> enrich(List<AppAppointment> apps) {
        if (apps.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> customerIds = apps.stream().map(AppAppointment::getCustomerId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> serviceIds = apps.stream().map(AppAppointment::getServiceId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> employeeIds = apps.stream().map(AppAppointment::getEmployeeId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> storeIds = apps.stream().map(AppAppointment::getStoreId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CrmCustomer> customers = customerIds.isEmpty() ? new java.util.HashMap<>() : customerMapper.selectBatchIds(customerIds).stream().collect(Collectors.toMap(CrmCustomer::getId, c -> c));
        Map<Long, SvcService> services = serviceIds.isEmpty() ? new java.util.HashMap<>() : serviceMapper.selectBatchIds(serviceIds).stream().collect(Collectors.toMap(SvcService::getId, s -> s));
        Map<Long, EmpEmployee> employees = employeeIds.isEmpty() ? new java.util.HashMap<>() : employeeMapper.selectBatchIds(employeeIds).stream().collect(Collectors.toMap(EmpEmployee::getId, e -> e));
        Map<Long, TenStore> stores = storeIds.isEmpty() ? new java.util.HashMap<>() : storeMapper.selectBatchIds(storeIds).stream().collect(Collectors.toMap(TenStore::getId, s -> s));
        List<Map<String, Object>> list = new ArrayList<>();
        for (AppAppointment a : apps) {
            CrmCustomer c = customers.get(a.getCustomerId());
            SvcService s = services.get(a.getServiceId());
            EmpEmployee e = employees.get(a.getEmployeeId());
            TenStore st = stores.get(a.getStoreId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("appointmentNo", a.getAppointmentNo());
            m.put("storeId", a.getStoreId());
            m.put("storeName", st == null ? null : st.getName());
            m.put("customerId", a.getCustomerId());
            m.put("customerName", c == null ? null : c.getName());
            m.put("customerPhone", c == null ? null : c.getPhone());
            m.put("serviceId", a.getServiceId());
            m.put("serviceName", s == null ? null : s.getName());
            m.put("durationMinutes", s == null ? null : s.getDurationMinutes());
            m.put("employeeId", a.getEmployeeId());
            m.put("employeeName", e == null ? null : e.getName());
            m.put("appointDate", a.getAppointDate());
            m.put("startTime", a.getStartTime());
            m.put("endTime", a.getEndTime());
            m.put("status", a.getStatus());
            m.put("source", a.getSource());
            m.put("remark", a.getRemark());
            m.put("cancelReason", a.getCancelReason());
            m.put("orderId", a.getOrderId());
            m.put("createdAt", a.getCreatedAt());
            list.add(m);
        }
        return list;
    }
}
