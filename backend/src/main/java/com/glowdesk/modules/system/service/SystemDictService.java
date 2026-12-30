package com.glowdesk.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.system.dto.DictDataRequest;
import com.glowdesk.modules.system.dto.DictTypeRequest;
import com.glowdesk.modules.system.entity.SysDictData;
import com.glowdesk.modules.system.entity.SysDictType;
import com.glowdesk.modules.system.mapper.SysDictDataMapper;
import com.glowdesk.modules.system.mapper.SysDictTypeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SystemDictService {

    private final SysDictTypeMapper typeMapper;
    private final SysDictDataMapper dataMapper;

    public List<SysDictType> types(String keyword) {
        return typeMapper.selectList(new LambdaQueryWrapper<SysDictType>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysDictType::getDictName, keyword).or().like(SysDictType::getDictType, keyword))
                .orderByAsc(SysDictType::getId));
    }

    public List<SysDictData> dataList(String dictType) {
        return dataMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                .eq(StringUtils.hasText(dictType), SysDictData::getDictType, dictType)
                .eq(SysDictData::getStatus, 1)
                .orderByAsc(SysDictData::getSortOrder).orderByAsc(SysDictData::getId));
    }

    public Map<String, List<SysDictData>> all() {
        Map<String, List<SysDictData>> result = new LinkedHashMap<>();
        for (SysDictData data : dataMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getStatus, 1).orderByAsc(SysDictData::getSortOrder).orderByAsc(SysDictData::getId))) {
            result.computeIfAbsent(data.getDictType(), k -> new java.util.ArrayList<>()).add(data);
        }
        return result;
    }

    @Transactional
    public SysDictType saveType(Long id, DictTypeRequest req) {
        long exists = typeMapper.selectCount(new LambdaQueryWrapper<SysDictType>()
                .eq(SysDictType::getDictType, req.getDictType()).ne(id != null, SysDictType::getId, id));
        if (exists > 0) {
            throw BizException.conflict("字典类型编码已存在");
        }
        if (id == null) {
            SysDictType type = new SysDictType();
            type.setDictName(req.getDictName());
            type.setDictType(req.getDictType());
            type.setStatus(req.getStatus() == null ? 1 : req.getStatus());
            type.setRemark(req.getRemark());
            typeMapper.insert(type);
            return type;
        }
        SysDictType type = typeMapper.selectById(id);
        if (type == null) {
            throw BizException.notFound("字典类型不存在");
        }
        String oldType = type.getDictType();
        type.setDictName(req.getDictName());
        type.setDictType(req.getDictType());
        if (req.getStatus() != null) {
            type.setStatus(req.getStatus());
        }
        type.setRemark(req.getRemark());
        typeMapper.updateById(type);
        if (!oldType.equals(req.getDictType())) {
            for (SysDictData data : dataMapper.selectList(new LambdaQueryWrapper<SysDictData>().eq(SysDictData::getDictType, oldType))) {
                data.setDictType(req.getDictType());
                dataMapper.updateById(data);
            }
        }
        return type;
    }

    @Transactional
    public void deleteType(Long id) {
        SysDictType type = typeMapper.selectById(id);
        if (type == null) {
            throw BizException.notFound("字典类型不存在");
        }
        Long count = dataMapper.selectCount(new LambdaQueryWrapper<SysDictData>().eq(SysDictData::getDictType, type.getDictType()));
        if (count != null && count > 0) {
            throw BizException.badRequest("该字典类型下存在字典数据，无法删除");
        }
        typeMapper.deleteById(id);
    }

    @Transactional
    public SysDictData saveData(Long id, DictDataRequest req) {
        if (id == null) {
            SysDictData data = new SysDictData();
            apply(data, req);
            dataMapper.insert(data);
            return data;
        }
        SysDictData data = dataMapper.selectById(id);
        if (data == null) {
            throw BizException.notFound("字典数据不存在");
        }
        apply(data, req);
        dataMapper.updateById(data);
        return data;
    }

    private void apply(SysDictData data, DictDataRequest req) {
        data.setDictType(req.getDictType());
        data.setDictLabel(req.getDictLabel());
        data.setDictValue(req.getDictValue());
        data.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        data.setTagType(req.getTagType());
        data.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        data.setRemark(req.getRemark());
    }

    @Transactional
    public void deleteData(Long id) {
        if (dataMapper.selectById(id) == null) {
            throw BizException.notFound("字典数据不存在");
        }
        dataMapper.deleteById(id);
    }
}
