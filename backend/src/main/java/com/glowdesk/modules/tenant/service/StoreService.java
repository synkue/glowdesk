package com.glowdesk.modules.tenant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.tenant.dto.StoreSaveRequest;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StoreService {

    private final TenStoreMapper storeMapper;
    private final TenantService tenantService;

    public List<TenStore> list(String keyword) {
        LambdaQueryWrapper<TenStore> wrapper = new LambdaQueryWrapper<TenStore>()
                .and(StringUtils.hasText(keyword), w -> w.like(TenStore::getName, keyword)
                        .or().like(TenStore::getStoreCode, keyword).or().like(TenStore::getPhone, keyword))
                .orderByAsc(TenStore::getId);
        List<TenStore> all = storeMapper.selectList(wrapper);
        Long ctxStore = TenantContext.getStoreId();
        if (ctxStore != null) {
            all = all.stream().filter(s -> s.getId().equals(ctxStore)).toList();
        } else if (!"ALL".equals(TenantContext.getDataScope()) && !TenantContext.getStoreIds().isEmpty()) {
            all = all.stream().filter(s -> TenantContext.getStoreIds().contains(s.getId())).toList();
        }
        return all;
    }

    public List<Map<String, Object>> options() {
        return list(null).stream().filter(s -> s.getStatus() != null && s.getStatus() == 1).map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("name", s.getName());
            m.put("isHeadquarter", s.getIsHeadquarter());
            m.put("businessStatus", s.getBusinessStatus());
            return m;
        }).toList();
    }

    public TenStore detail(Long id) {
        TenStore store = storeMapper.selectById(id);
        if (store == null) {
            throw BizException.notFound("门店不存在");
        }
        return store;
    }

    @Transactional
    public TenStore create(StoreSaveRequest req) {
        Long tenantId = TenantContext.getTenantId();
        tenantService.assertStoreQuota(tenantId);
        String code = StringUtils.hasText(req.getStoreCode()) ? req.getStoreCode().trim().toUpperCase() : nextStoreCode(tenantId);
        long exists = storeMapper.selectCount(new LambdaQueryWrapper<TenStore>().eq(TenStore::getStoreCode, code));
        if (exists > 0) {
            throw BizException.conflict("门店编码已存在");
        }
        TenStore store = new TenStore();
        store.setTenantId(tenantId);
        store.setStoreCode(code);
        apply(store, req);
        store.setIsHeadquarter(false);
        store.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        storeMapper.insert(store);
        return store;
    }

    @Transactional
    public TenStore update(Long id, StoreSaveRequest req) {
        TenStore store = storeMapper.selectById(id);
        if (store == null) {
            throw BizException.notFound("门店不存在");
        }
        if (StringUtils.hasText(req.getStoreCode()) && !req.getStoreCode().trim().equalsIgnoreCase(store.getStoreCode())) {
            long exists = storeMapper.selectCount(new LambdaQueryWrapper<TenStore>()
                    .eq(TenStore::getStoreCode, req.getStoreCode().trim().toUpperCase()).ne(TenStore::getId, id));
            if (exists > 0) {
                throw BizException.conflict("门店编码已存在");
            }
            store.setStoreCode(req.getStoreCode().trim().toUpperCase());
        }
        apply(store, req);
        if (req.getStatus() != null) {
            store.setStatus(req.getStatus());
        }
        storeMapper.updateById(store);
        return store;
    }

    @Transactional
    public void delete(Long id) {
        TenStore store = storeMapper.selectById(id);
        if (store == null) {
            throw BizException.notFound("门店不存在");
        }
        if (Boolean.TRUE.equals(store.getIsHeadquarter())) {
            throw BizException.badRequest("总部门店不能删除");
        }
        storeMapper.deleteById(id);
    }

    private void apply(TenStore store, StoreSaveRequest req) {
        store.setName(req.getName().trim());
        store.setPhone(req.getPhone());
        store.setAddress(req.getAddress());
        store.setManagerId(req.getManagerId());
        store.setBusinessStatus(StringUtils.hasText(req.getBusinessStatus()) ? req.getBusinessStatus() : "OPEN");
        store.setOpenTime(req.getOpenTime() == null ? java.time.LocalTime.of(9, 0) : req.getOpenTime());
        store.setCloseTime(req.getCloseTime() == null ? java.time.LocalTime.of(21, 0) : req.getCloseTime());
        store.setDescription(req.getDescription());
        store.setImageUrl(req.getImageUrl());
    }

    private String nextStoreCode(Long tenantId) {
        long count = storeMapper.selectCount(new LambdaQueryWrapper<TenStore>().eq(TenStore::getTenantId, tenantId));
        for (int i = 0; i < 20; i++) {
            String code = "S" + String.format("%03d", count + 1 + i);
            if (storeMapper.selectCount(new LambdaQueryWrapper<TenStore>().eq(TenStore::getStoreCode, code)) == 0) {
                return code;
            }
        }
        throw BizException.conflict("生成门店编码失败");
    }
}
