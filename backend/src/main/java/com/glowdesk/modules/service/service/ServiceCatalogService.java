package com.glowdesk.modules.service.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.service.dto.ServiceSaveRequest;
import com.glowdesk.modules.service.dto.StorePricesRequest;
import com.glowdesk.modules.service.entity.SvcCategory;
import com.glowdesk.modules.service.entity.SvcService;
import com.glowdesk.modules.service.entity.SvcStorePrice;
import com.glowdesk.modules.service.mapper.SvcCategoryMapper;
import com.glowdesk.modules.service.mapper.SvcServiceMapper;
import com.glowdesk.modules.service.mapper.SvcStorePriceMapper;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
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
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ServiceCatalogService {

    private final SvcCategoryMapper categoryMapper;
    private final SvcServiceMapper serviceMapper;
    private final SvcStorePriceMapper storePriceMapper;
    private final TenStoreMapper storeMapper;

    public List<SvcCategory> categories() {
        return categoryMapper.selectList(new LambdaQueryWrapper<SvcCategory>().orderByAsc(SvcCategory::getSortOrder).orderByAsc(SvcCategory::getId));
    }

    @Transactional
    public SvcCategory saveCategory(Long id, Map<String, Object> body) {
        String name = body.get("name") == null ? null : String.valueOf(body.get("name")).trim();
        if (!StringUtils.hasText(name)) {
            throw BizException.badRequest("请输入分类名称");
        }
        Integer sortOrder = body.get("sortOrder") == null ? 0 : Integer.parseInt(String.valueOf(body.get("sortOrder")));
        Integer status = body.get("status") == null ? 1 : Integer.parseInt(String.valueOf(body.get("status")));
        if (id == null) {
            SvcCategory category = new SvcCategory();
            category.setTenantId(TenantContext.getTenantId());
            category.setName(name);
            category.setSortOrder(sortOrder);
            category.setStatus(status);
            categoryMapper.insert(category);
            return category;
        }
        SvcCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw BizException.notFound("服务分类不存在");
        }
        category.setName(name);
        category.setSortOrder(sortOrder);
        category.setStatus(status);
        categoryMapper.updateById(category);
        return category;
    }

    @Transactional
    public void deleteCategory(Long id) {
        if (categoryMapper.selectById(id) == null) {
            throw BizException.notFound("服务分类不存在");
        }
        long count = serviceMapper.selectCount(new LambdaQueryWrapper<SvcService>().eq(SvcService::getCategoryId, id));
        if (count > 0) {
            throw BizException.badRequest("该分类下存在服务项目，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    public PageResult<Map<String, Object>> page(String keyword, Long categoryId, Integer status, long page, long size) {
        LambdaQueryWrapper<SvcService> wrapper = new LambdaQueryWrapper<SvcService>()
                .like(StringUtils.hasText(keyword), SvcService::getName, keyword)
                .eq(categoryId != null, SvcService::getCategoryId, categoryId)
                .eq(status != null, SvcService::getStatus, status)
                .orderByAsc(SvcService::getSortOrder).orderByDesc(SvcService::getId);
        Page<SvcService> result = serviceMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        Map<Long, String> categoryNames = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(SvcCategory::getId, SvcCategory::getName));
        List<Map<String, Object>> records = new ArrayList<>();
        for (SvcService s : result.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("name", s.getName());
            m.put("categoryId", s.getCategoryId());
            m.put("categoryName", categoryNames.get(s.getCategoryId()));
            m.put("imageUrl", s.getImageUrl());
            m.put("durationMinutes", s.getDurationMinutes());
            m.put("standardPrice", s.getStandardPrice());
            m.put("memberPrice", s.getMemberPrice());
            m.put("description", s.getDescription());
            m.put("status", s.getStatus());
            m.put("sortOrder", s.getSortOrder());
            records.add(m);
        }
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    public List<Map<String, Object>> options() {
        Long storeId = TenantContext.getStoreId();
        List<SvcService> services = serviceMapper.selectList(new LambdaQueryWrapper<SvcService>()
                .eq(SvcService::getStatus, 1).orderByAsc(SvcService::getSortOrder).orderByAsc(SvcService::getId));
        Map<Long, SvcStorePrice> priceMap = new LinkedHashMap<>();
        if (storeId != null) {
            storePriceMapper.selectList(new LambdaQueryWrapper<SvcStorePrice>()
                            .eq(SvcStorePrice::getStoreId, storeId).eq(SvcStorePrice::getEnabled, true))
                    .forEach(p -> priceMap.put(p.getServiceId(), p));
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (SvcService s : services) {
            SvcStorePrice override = priceMap.get(s.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("name", s.getName());
            m.put("categoryId", s.getCategoryId());
            m.put("durationMinutes", s.getDurationMinutes());
            m.put("standardPrice", override != null ? override.getStandardPrice() : s.getStandardPrice());
            m.put("memberPrice", override != null ? override.getMemberPrice() : s.getMemberPrice());
            m.put("storePriceOverride", override != null);
            list.add(m);
        }
        return list;
    }

    public Map<String, Object> detail(Long id) {
        SvcService service = serviceMapper.selectById(id);
        if (service == null) {
            throw BizException.notFound("服务项目不存在");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("service", service);
        result.put("storePrices", storePriceMapper.selectList(new LambdaQueryWrapper<SvcStorePrice>()
                .eq(SvcStorePrice::getServiceId, id)));
        return result;
    }

    @Transactional
    public SvcService create(ServiceSaveRequest req) {
        validateCategory(req.getCategoryId());
        SvcService service = new SvcService();
        service.setTenantId(TenantContext.getTenantId());
        apply(service, req);
        service.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        service.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        serviceMapper.insert(service);
        return service;
    }

    @Transactional
    public SvcService update(Long id, ServiceSaveRequest req) {
        SvcService service = serviceMapper.selectById(id);
        if (service == null) {
            throw BizException.notFound("服务项目不存在");
        }
        validateCategory(req.getCategoryId());
        apply(service, req);
        if (req.getStatus() != null) {
            service.setStatus(req.getStatus());
        }
        if (req.getSortOrder() != null) {
            service.setSortOrder(req.getSortOrder());
        }
        serviceMapper.updateById(service);
        return service;
    }

    @Transactional
    public void delete(Long id) {
        if (serviceMapper.selectById(id) == null) {
            throw BizException.notFound("服务项目不存在");
        }
        serviceMapper.deleteById(id);
    }

    @Transactional
    public void saveStorePrices(Long serviceId, StorePricesRequest req) {
        SvcService service = serviceMapper.selectById(serviceId);
        if (service == null) {
            throw BizException.notFound("服务项目不存在");
        }
        for (StorePricesRequest.Item item : req.getItems()) {
            if (storeMapper.selectById(item.getStoreId()) == null) {
                throw BizException.badRequest("门店不存在: " + item.getStoreId());
            }
            SvcStorePrice existing = storePriceMapper.selectOne(new LambdaQueryWrapper<SvcStorePrice>()
                    .eq(SvcStorePrice::getServiceId, serviceId).eq(SvcStorePrice::getStoreId, item.getStoreId()));
            if (existing == null) {
                SvcStorePrice price = new SvcStorePrice();
                price.setTenantId(TenantContext.getTenantId());
                price.setStoreId(item.getStoreId());
                price.setServiceId(serviceId);
                price.setStandardPrice(item.getStandardPrice());
                price.setMemberPrice(item.getMemberPrice());
                price.setEnabled(item.getEnabled() == null || item.getEnabled());
                storePriceMapper.insert(price);
            } else {
                existing.setStandardPrice(item.getStandardPrice());
                existing.setMemberPrice(item.getMemberPrice());
                existing.setEnabled(item.getEnabled() == null || item.getEnabled());
                storePriceMapper.updateById(existing);
            }
        }
    }

    /**
     * 解析服务在某门店的标准价格（门店差异定价优先）
     */
    public BigDecimal resolveStandardPrice(Long serviceId, Long storeId) {
        SvcService service = serviceMapper.selectById(serviceId);
        if (service == null) {
            throw BizException.notFound("服务项目不存在");
        }
        if (storeId != null) {
            SvcStorePrice override = storePriceMapper.selectOne(new LambdaQueryWrapper<SvcStorePrice>()
                    .eq(SvcStorePrice::getServiceId, serviceId).eq(SvcStorePrice::getStoreId, storeId)
                    .eq(SvcStorePrice::getEnabled, true));
            if (override != null) {
                return override.getStandardPrice();
            }
        }
        return service.getStandardPrice();
    }

    private void validateCategory(Long categoryId) {
        if (categoryId != null && categoryMapper.selectById(categoryId) == null) {
            throw BizException.badRequest("服务分类不存在");
        }
    }

    private void apply(SvcService service, ServiceSaveRequest req) {
        service.setCategoryId(req.getCategoryId());
        service.setName(req.getName().trim());
        service.setImageUrl(req.getImageUrl());
        service.setDurationMinutes(req.getDurationMinutes());
        service.setStandardPrice(req.getStandardPrice());
        service.setMemberPrice(req.getMemberPrice());
        service.setDescription(req.getDescription());
    }
}
