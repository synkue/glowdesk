package com.glowdesk.modules.employee.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.employee.dto.EmployeeSaveRequest;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.entity.EmpService;
import com.glowdesk.modules.employee.mapper.EmpEmployeeMapper;
import com.glowdesk.modules.employee.mapper.EmpServiceMapper;
import com.glowdesk.modules.service.entity.SvcService;
import com.glowdesk.modules.service.mapper.SvcServiceMapper;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import com.glowdesk.modules.tenant.service.TenantService;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmpEmployeeMapper employeeMapper;
    private final EmpServiceMapper empServiceMapper;
    private final SvcServiceMapper svcServiceMapper;
    private final TenStoreMapper storeMapper;
    private final TenantService tenantService;

    public PageResult<Map<String, Object>> page(String keyword, Long storeId, Integer status, long page, long size) {
        Long effectiveStoreId = effectiveStoreId(storeId);
        LambdaQueryWrapper<EmpEmployee> wrapper = new LambdaQueryWrapper<EmpEmployee>()
                .and(StringUtils.hasText(keyword), w -> w.like(EmpEmployee::getName, keyword)
                        .or().like(EmpEmployee::getPhone, keyword).or().like(EmpEmployee::getEmployeeNo, keyword))
                .eq(effectiveStoreId != null, EmpEmployee::getStoreId, effectiveStoreId)
                .eq(status != null, EmpEmployee::getStatus, status)
                .orderByAsc(EmpEmployee::getStoreId).orderByAsc(EmpEmployee::getId);
        Page<EmpEmployee> result = employeeMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        Map<Long, String> storeNames = storeMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenStore::getId, TenStore::getName));
        List<Long> ids = result.getRecords().stream().map(EmpEmployee::getId).toList();
        Map<Long, List<Long>> servicesByEmp = new LinkedHashMap<>();
        if (!ids.isEmpty()) {
            for (EmpService es : empServiceMapper.selectList(new LambdaQueryWrapper<EmpService>().in(EmpService::getEmployeeId, ids))) {
                servicesByEmp.computeIfAbsent(es.getEmployeeId(), k -> new ArrayList<>()).add(es.getServiceId());
            }
        }
        List<Map<String, Object>> records = new ArrayList<>();
        for (EmpEmployee e : result.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("storeId", e.getStoreId());
            m.put("storeName", storeNames.get(e.getStoreId()));
            m.put("employeeNo", e.getEmployeeNo());
            m.put("name", e.getName());
            m.put("gender", e.getGender());
            m.put("phone", e.getPhone());
            m.put("position", e.getPosition());
            m.put("level", e.getLevel());
            m.put("avatar", e.getAvatar());
            m.put("baseSalary", e.getBaseSalary());
            m.put("hireDate", e.getHireDate());
            m.put("status", e.getStatus());
            m.put("remark", e.getRemark());
            m.put("serviceIds", servicesByEmp.getOrDefault(e.getId(), List.of()));
            records.add(m);
        }
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    public List<Map<String, Object>> options(Long storeId, Long serviceId) {
        Long effectiveStoreId = effectiveStoreId(storeId);
        LambdaQueryWrapper<EmpEmployee> wrapper = new LambdaQueryWrapper<EmpEmployee>()
                .eq(EmpEmployee::getStatus, 1)
                .eq(effectiveStoreId != null, EmpEmployee::getStoreId, effectiveStoreId)
                .orderByAsc(EmpEmployee::getId);
        List<EmpEmployee> employees = employeeMapper.selectList(wrapper);
        if (serviceId != null) {
            Set<Long> empIds = empServiceMapper.selectList(new LambdaQueryWrapper<EmpService>()
                            .eq(EmpService::getServiceId, serviceId)).stream()
                    .map(EmpService::getEmployeeId).collect(Collectors.toSet());
            boolean hasSkills = empServiceMapper.selectCount(new LambdaQueryWrapper<EmpService>()) > 0;
            if (hasSkills) {
                employees = employees.stream().filter(e -> empIds.contains(e.getId())).toList();
            }
        }
        Map<Long, String> storeNames = storeMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenStore::getId, TenStore::getName));
        List<Map<String, Object>> list = new ArrayList<>();
        for (EmpEmployee e : employees) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("name", e.getName());
            m.put("storeId", e.getStoreId());
            m.put("storeName", storeNames.get(e.getStoreId()));
            m.put("position", e.getPosition());
            m.put("level", e.getLevel());
            m.put("avatar", e.getAvatar());
            list.add(m);
        }
        return list;
    }

    public Map<String, Object> detail(Long id) {
        EmpEmployee e = requireEmployee(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee", e);
        TenStore store = e.getStoreId() == null ? null : storeMapper.selectById(e.getStoreId());
        result.put("storeName", store == null ? null : store.getName());
        List<Long> serviceIds = empServiceMapper.selectList(new LambdaQueryWrapper<EmpService>()
                .eq(EmpService::getEmployeeId, id)).stream().map(EmpService::getServiceId).toList();
        result.put("serviceIds", serviceIds);
        return result;
    }

    @Transactional
    public EmpEmployee create(EmployeeSaveRequest req) {
        Long tenantId = TenantContext.getTenantId();
        tenantService.assertEmployeeQuota(tenantId);
        Long storeId = req.getStoreId() != null ? req.getStoreId() : TenantContext.getStoreId();
        if (storeId == null) {
            TenStore first = storeMapper.selectOne(new LambdaQueryWrapper<TenStore>().orderByAsc(TenStore::getId).last("LIMIT 1"));
            storeId = first == null ? null : first.getId();
        }
        if (storeId != null && storeMapper.selectById(storeId) == null) {
            throw BizException.badRequest("所属门店不存在");
        }
        String employeeNo = StringUtils.hasText(req.getEmployeeNo()) ? req.getEmployeeNo().trim().toUpperCase() : nextEmployeeNo(tenantId);
        long exists = employeeMapper.selectCount(new LambdaQueryWrapper<EmpEmployee>().eq(EmpEmployee::getEmployeeNo, employeeNo));
        if (exists > 0) {
            throw BizException.conflict("员工编号已存在");
        }
        EmpEmployee employee = new EmpEmployee();
        employee.setTenantId(tenantId);
        employee.setStoreId(storeId);
        employee.setEmployeeNo(employeeNo);
        apply(employee, req);
        employee.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        employeeMapper.insert(employee);
        return employee;
    }

    @Transactional
    public EmpEmployee update(Long id, EmployeeSaveRequest req) {
        EmpEmployee employee = requireEmployee(id);
        if (StringUtils.hasText(req.getEmployeeNo()) && !req.getEmployeeNo().trim().equalsIgnoreCase(employee.getEmployeeNo())) {
            long exists = employeeMapper.selectCount(new LambdaQueryWrapper<EmpEmployee>()
                    .eq(EmpEmployee::getEmployeeNo, req.getEmployeeNo().trim().toUpperCase()).ne(EmpEmployee::getId, id));
            if (exists > 0) {
                throw BizException.conflict("员工编号已存在");
            }
            employee.setEmployeeNo(req.getEmployeeNo().trim().toUpperCase());
        }
        if (req.getStoreId() != null) {
            if (storeMapper.selectById(req.getStoreId()) == null) {
                throw BizException.badRequest("所属门店不存在");
            }
            employee.setStoreId(req.getStoreId());
        }
        apply(employee, req);
        if (req.getStatus() != null) {
            employee.setStatus(req.getStatus());
        }
        employeeMapper.updateById(employee);
        return employee;
    }

    @Transactional
    public void delete(Long id) {
        requireEmployee(id);
        employeeMapper.deleteById(id);
    }

    @Transactional
    public void saveSkills(Long employeeId, List<Long> serviceIds) {
        requireEmployee(employeeId);
        empServiceMapper.delete(new LambdaQueryWrapper<EmpService>().eq(EmpService::getEmployeeId, employeeId));
        if (serviceIds == null || serviceIds.isEmpty()) {
            return;
        }
        List<SvcService> services = svcServiceMapper.selectBatchIds(serviceIds);
        Set<Long> valid = services.stream().map(SvcService::getId).collect(Collectors.toSet());
        for (Long serviceId : serviceIds) {
            if (valid.contains(serviceId)) {
                EmpService es = new EmpService();
                es.setTenantId(TenantContext.getTenantId());
                es.setEmployeeId(employeeId);
                es.setServiceId(serviceId);
                empServiceMapper.insert(es);
            }
        }
    }

    public EmpEmployee requireEmployee(Long id) {
        EmpEmployee employee = employeeMapper.selectById(id);
        if (employee == null) {
            throw BizException.notFound("员工不存在");
        }
        return employee;
    }

    private Long effectiveStoreId(Long requested) {
        Long ctxStore = TenantContext.getStoreId();
        if (ctxStore != null) {
            return ctxStore;
        }
        return requested;
    }

    private void apply(EmpEmployee employee, EmployeeSaveRequest req) {
        employee.setName(req.getName().trim());
        employee.setGender(StringUtils.hasText(req.getGender()) ? req.getGender() : "UNKNOWN");
        employee.setPhone(req.getPhone());
        employee.setPosition(req.getPosition());
        employee.setLevel(req.getLevel());
        employee.setAvatar(req.getAvatar());
        employee.setBaseSalary(req.getBaseSalary() == null ? BigDecimal.ZERO : req.getBaseSalary());
        employee.setHireDate(req.getHireDate());
        employee.setRemark(req.getRemark());
    }

    private String nextEmployeeNo(Long tenantId) {
        long count = employeeMapper.selectCount(new LambdaQueryWrapper<EmpEmployee>().eq(EmpEmployee::getTenantId, tenantId));
        for (int i = 0; i < 30; i++) {
            String no = "E" + String.format("%04d", count + 1 + i);
            if (employeeMapper.selectCount(new LambdaQueryWrapper<EmpEmployee>().eq(EmpEmployee::getEmployeeNo, no)) == 0) {
                return no;
            }
        }
        throw BizException.conflict("生成员工编号失败");
    }
}
