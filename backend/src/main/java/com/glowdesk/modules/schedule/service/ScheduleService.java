package com.glowdesk.modules.schedule.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.mapper.EmpEmployeeMapper;
import com.glowdesk.modules.schedule.dto.AttendanceSaveRequest;
import com.glowdesk.modules.schedule.dto.LeaveSaveRequest;
import com.glowdesk.modules.schedule.dto.ScheduleBatchRequest;
import com.glowdesk.modules.schedule.dto.ScheduleSaveRequest;
import com.glowdesk.modules.schedule.dto.ShiftChangeRequest;
import com.glowdesk.modules.schedule.entity.SchAttendance;
import com.glowdesk.modules.schedule.entity.SchLeave;
import com.glowdesk.modules.schedule.entity.SchSchedule;
import com.glowdesk.modules.schedule.entity.SchShiftChange;
import com.glowdesk.modules.schedule.mapper.SchAttendanceMapper;
import com.glowdesk.modules.schedule.mapper.SchLeaveMapper;
import com.glowdesk.modules.schedule.mapper.SchScheduleMapper;
import com.glowdesk.modules.schedule.mapper.SchShiftChangeMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final SchScheduleMapper scheduleMapper;
    private final SchLeaveMapper leaveMapper;
    private final SchAttendanceMapper attendanceMapper;
    private final SchShiftChangeMapper shiftChangeMapper;
    private final EmpEmployeeMapper employeeMapper;

    public List<Map<String, Object>> list(LocalDate start, LocalDate end, Long storeId, Long employeeId) {
        LocalDate from = start == null ? LocalDate.now().with(java.time.DayOfWeek.MONDAY) : start;
        LocalDate to = end == null ? from.plusDays(6) : end;
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 62) {
            throw BizException.badRequest("排班查询日期范围不合法（最多 62 天）");
        }
        Long effectiveStoreId = effectiveStoreId(storeId);
        List<SchSchedule> list = scheduleMapper.selectList(new LambdaQueryWrapper<SchSchedule>()
                .between(SchSchedule::getWorkDate, from, to)
                .eq(effectiveStoreId != null, SchSchedule::getStoreId, effectiveStoreId)
                .eq(employeeId != null, SchSchedule::getEmployeeId, employeeId)
                .orderByAsc(SchSchedule::getWorkDate).orderByAsc(SchSchedule::getEmployeeId));
        return enrich(list, SchSchedule::getEmployeeId, (s, emp) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("employeeId", s.getEmployeeId());
            m.put("employeeName", emp == null ? null : emp.getName());
            m.put("storeId", s.getStoreId());
            m.put("workDate", s.getWorkDate());
            m.put("startTime", s.getStartTime());
            m.put("endTime", s.getEndTime());
            m.put("shiftType", s.getShiftType());
            m.put("remark", s.getRemark());
            return m;
        });
    }

    @Transactional
    public SchSchedule upsert(ScheduleSaveRequest req) {
        return upsertInternal(req.getEmployeeId(), req.getStoreId(), req.getWorkDate(),
                req.getStartTime(), req.getEndTime(), req.getShiftType(), req.getRemark());
    }

    @Transactional
    public int batch(ScheduleBatchRequest req) {
        if (req.getEndDate().isBefore(req.getStartDate())) {
            throw BizException.badRequest("结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(req.getStartDate(), req.getEndDate()) > 62) {
            throw BizException.badRequest("批量排班最多支持 62 天");
        }
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw BizException.badRequest("下班时间必须晚于上班时间");
        }
        int count = 0;
        for (Long employeeId : req.getEmployeeIds()) {
            for (LocalDate date = req.getStartDate(); !date.isAfter(req.getEndDate()); date = date.plusDays(1)) {
                upsertInternal(employeeId, null, date, req.getStartTime(), req.getEndTime(), req.getShiftType(), req.getRemark());
                count++;
            }
        }
        return count;
    }

    private SchSchedule upsertInternal(Long employeeId, Long storeId, LocalDate workDate,
                                       LocalTime startTime, LocalTime endTime, String shiftType, String remark) {
        EmpEmployee employee = employeeMapper.selectById(employeeId);
        if (employee == null) {
            throw BizException.notFound("员工不存在");
        }
        if (!endTime.isAfter(startTime)) {
            throw BizException.badRequest("下班时间必须晚于上班时间");
        }
        Long effectiveStore = storeId != null ? storeId : (TenantContext.getStoreId() != null ? TenantContext.getStoreId() : employee.getStoreId());
        if (effectiveStore == null) {
            throw BizException.badRequest("请选择门店");
        }
        SchSchedule existing = scheduleMapper.selectOne(new LambdaQueryWrapper<SchSchedule>()
                .eq(SchSchedule::getEmployeeId, employeeId).eq(SchSchedule::getWorkDate, workDate));
        if (existing != null) {
            existing.setStoreId(effectiveStore);
            existing.setStartTime(startTime);
            existing.setEndTime(endTime);
            existing.setShiftType(StringUtils.hasText(shiftType) ? shiftType : "FULL");
            existing.setRemark(remark);
            scheduleMapper.updateById(existing);
            return existing;
        }
        SchSchedule schedule = new SchSchedule();
        schedule.setTenantId(TenantContext.getTenantId());
        schedule.setStoreId(effectiveStore);
        schedule.setEmployeeId(employeeId);
        schedule.setWorkDate(workDate);
        schedule.setStartTime(startTime);
        schedule.setEndTime(endTime);
        schedule.setShiftType(StringUtils.hasText(shiftType) ? shiftType : "FULL");
        schedule.setRemark(remark);
        scheduleMapper.insert(schedule);
        return schedule;
    }

    @Transactional
    public void delete(Long id) {
        if (scheduleMapper.selectById(id) == null) {
            throw BizException.notFound("排班记录不存在");
        }
        scheduleMapper.deleteById(id);
    }

    public List<Map<String, Object>> leaves(String status, Long employeeId) {
        List<SchLeave> list = leaveMapper.selectList(new LambdaQueryWrapper<SchLeave>()
                .eq(StringUtils.hasText(status), SchLeave::getStatus, status)
                .eq(employeeId != null, SchLeave::getEmployeeId, employeeId)
                .orderByDesc(SchLeave::getCreatedAt));
        return enrich(list, SchLeave::getEmployeeId, (l, emp) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("employeeId", l.getEmployeeId());
            m.put("employeeName", emp == null ? null : emp.getName());
            m.put("storeId", l.getStoreId());
            m.put("leaveType", l.getLeaveType());
            m.put("startDate", l.getStartDate());
            m.put("endDate", l.getEndDate());
            m.put("reason", l.getReason());
            m.put("status", l.getStatus());
            m.put("approverRemark", l.getApproverRemark());
            m.put("createdAt", l.getCreatedAt());
            return m;
        });
    }

    @Transactional
    public SchLeave applyLeave(LeaveSaveRequest req) {
        EmpEmployee employee = employeeMapper.selectById(req.getEmployeeId());
        if (employee == null) {
            throw BizException.notFound("员工不存在");
        }
        if (req.getEndDate().isBefore(req.getStartDate())) {
            throw BizException.badRequest("结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(req.getStartDate(), req.getEndDate()) > 60) {
            throw BizException.badRequest("单次请假不能超过 60 天");
        }
        SchLeave leave = new SchLeave();
        leave.setTenantId(TenantContext.getTenantId());
        leave.setStoreId(req.getStoreId() != null ? req.getStoreId() : employee.getStoreId());
        leave.setEmployeeId(req.getEmployeeId());
        leave.setLeaveType(StringUtils.hasText(req.getLeaveType()) ? req.getLeaveType() : "PERSONAL");
        leave.setStartDate(req.getStartDate());
        leave.setEndDate(req.getEndDate());
        leave.setReason(req.getReason());
        leave.setStatus("PENDING");
        leaveMapper.insert(leave);
        return leave;
    }

    @Transactional
    public SchLeave approveLeave(Long id, boolean approved, String remark) {
        SchLeave leave = leaveMapper.selectById(id);
        if (leave == null) {
            throw BizException.notFound("请假记录不存在");
        }
        if (!"PENDING".equals(leave.getStatus())) {
            throw BizException.badRequest("该请假申请已处理");
        }
        leave.setStatus(approved ? "APPROVED" : "REJECTED");
        leave.setApproverId(TenantContext.getUserId());
        leave.setApproverRemark(remark);
        leaveMapper.updateById(leave);
        if (approved) {
            for (LocalDate d = leave.getStartDate(); !d.isAfter(leave.getEndDate()); d = d.plusDays(1)) {
                SchAttendance existing = attendanceMapper.selectOne(new LambdaQueryWrapper<SchAttendance>()
                        .eq(SchAttendance::getEmployeeId, leave.getEmployeeId()).eq(SchAttendance::getWorkDate, d));
                if (existing == null) {
                    SchAttendance att = new SchAttendance();
                    att.setTenantId(leave.getTenantId());
                    att.setStoreId(leave.getStoreId());
                    att.setEmployeeId(leave.getEmployeeId());
                    att.setWorkDate(d);
                    att.setStatus("LEAVE");
                    att.setRemark("请假审批通过");
                    attendanceMapper.insert(att);
                } else {
                    existing.setStatus("LEAVE");
                    existing.setRemark("请假审批通过");
                    attendanceMapper.updateById(existing);
                }
            }
        }
        return leave;
    }

    public List<Map<String, Object>> attendance(LocalDate date, Long employeeId) {
        LocalDate d = date == null ? LocalDate.now() : date;
        Long effectiveStoreId = TenantContext.getStoreId();
        List<SchAttendance> list = attendanceMapper.selectList(new LambdaQueryWrapper<SchAttendance>()
                .eq(SchAttendance::getWorkDate, d)
                .eq(effectiveStoreId != null, SchAttendance::getStoreId, effectiveStoreId)
                .eq(employeeId != null, SchAttendance::getEmployeeId, employeeId));
        return enrich(list, SchAttendance::getEmployeeId, (a, emp) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("employeeId", a.getEmployeeId());
            m.put("employeeName", emp == null ? null : emp.getName());
            m.put("workDate", a.getWorkDate());
            m.put("checkIn", a.getCheckIn());
            m.put("checkOut", a.getCheckOut());
            m.put("status", a.getStatus());
            m.put("remark", a.getRemark());
            return m;
        });
    }

    @Transactional
    public SchAttendance saveAttendance(AttendanceSaveRequest req) {
        EmpEmployee employee = employeeMapper.selectById(req.getEmployeeId());
        if (employee == null) {
            throw BizException.notFound("员工不存在");
        }
        SchAttendance existing = attendanceMapper.selectOne(new LambdaQueryWrapper<SchAttendance>()
                .eq(SchAttendance::getEmployeeId, req.getEmployeeId()).eq(SchAttendance::getWorkDate, req.getWorkDate()));
        if (existing != null) {
            existing.setCheckIn(req.getCheckIn());
            existing.setCheckOut(req.getCheckOut());
            existing.setStatus(StringUtils.hasText(req.getStatus()) ? req.getStatus() : "NORMAL");
            existing.setRemark(req.getRemark());
            attendanceMapper.updateById(existing);
            return existing;
        }
        SchAttendance att = new SchAttendance();
        att.setTenantId(TenantContext.getTenantId());
        att.setStoreId(req.getStoreId() != null ? req.getStoreId() : employee.getStoreId());
        att.setEmployeeId(req.getEmployeeId());
        att.setWorkDate(req.getWorkDate());
        att.setCheckIn(req.getCheckIn());
        att.setCheckOut(req.getCheckOut());
        att.setStatus(StringUtils.hasText(req.getStatus()) ? req.getStatus() : "NORMAL");
        att.setRemark(req.getRemark());
        attendanceMapper.insert(att);
        return att;
    }

    public List<Map<String, Object>> shiftChanges(String status) {
        List<SchShiftChange> list = shiftChangeMapper.selectList(new LambdaQueryWrapper<SchShiftChange>()
                .eq(StringUtils.hasText(status), SchShiftChange::getStatus, status)
                .orderByDesc(SchShiftChange::getCreatedAt));
        return enrich(list, SchShiftChange::getEmployeeId, (c, emp) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("employeeId", c.getEmployeeId());
            m.put("employeeName", emp == null ? null : emp.getName());
            m.put("targetDate", c.getTargetDate());
            m.put("targetStartTime", c.getTargetStartTime());
            m.put("targetEndTime", c.getTargetEndTime());
            m.put("reason", c.getReason());
            m.put("status", c.getStatus());
            m.put("createdAt", c.getCreatedAt());
            return m;
        });
    }

    @Transactional
    public SchShiftChange applyShiftChange(ShiftChangeRequest req) {
        EmpEmployee employee = employeeMapper.selectById(req.getEmployeeId());
        if (employee == null) {
            throw BizException.notFound("员工不存在");
        }
        if (!req.getTargetEndTime().isAfter(req.getTargetStartTime())) {
            throw BizException.badRequest("调整后下班时间必须晚于上班时间");
        }
        SchShiftChange change = new SchShiftChange();
        change.setTenantId(TenantContext.getTenantId());
        change.setStoreId(req.getStoreId() != null ? req.getStoreId() : employee.getStoreId());
        change.setEmployeeId(req.getEmployeeId());
        change.setTargetDate(req.getTargetDate());
        change.setTargetStartTime(req.getTargetStartTime());
        change.setTargetEndTime(req.getTargetEndTime());
        change.setReason(req.getReason());
        change.setStatus("PENDING");
        shiftChangeMapper.insert(change);
        return change;
    }

    @Transactional
    public SchShiftChange approveShiftChange(Long id, boolean approved) {
        SchShiftChange change = shiftChangeMapper.selectById(id);
        if (change == null) {
            throw BizException.notFound("调班申请不存在");
        }
        if (!"PENDING".equals(change.getStatus())) {
            throw BizException.badRequest("该调班申请已处理");
        }
        change.setStatus(approved ? "APPROVED" : "REJECTED");
        change.setApproverId(TenantContext.getUserId());
        shiftChangeMapper.updateById(change);
        if (approved) {
            upsertInternal(change.getEmployeeId(), change.getStoreId(), change.getTargetDate(),
                    change.getTargetStartTime(), change.getTargetEndTime(), "FULL", "调班生效");
        }
        return change;
    }

    private Long effectiveStoreId(Long requested) {
        Long ctxStore = TenantContext.getStoreId();
        if (ctxStore != null) {
            return ctxStore;
        }
        return requested;
    }

    private <T> List<Map<String, Object>> enrich(List<T> list, java.util.function.Function<T, Long> empIdGetter,
                                                 java.util.function.BiFunction<T, EmpEmployee, Map<String, Object>> mapper) {
        if (list.isEmpty()) {
            return new ArrayList<>();
        }
        Collection<Long> ids = list.stream().map(empIdGetter).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, EmpEmployee> empMap = ids.isEmpty() ? Map.of()
                : employeeMapper.selectList(new LambdaQueryWrapper<EmpEmployee>().in(EmpEmployee::getId, ids)).stream()
                .collect(Collectors.toMap(EmpEmployee::getId, e -> e));
        List<Map<String, Object>> result = new ArrayList<>();
        for (T item : list) {
            result.add(mapper.apply(item, empMap.get(empIdGetter.apply(item))));
        }
        return result;
    }
}
