package com.glowdesk.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.modules.system.dto.DeptSaveRequest;
import com.glowdesk.modules.system.dto.PostSaveRequest;
import com.glowdesk.modules.system.entity.SysDept;
import com.glowdesk.modules.system.entity.SysPost;
import com.glowdesk.modules.system.mapper.SysDeptMapper;
import com.glowdesk.modules.system.mapper.SysPostMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SystemOrgService {

    private final SysDeptMapper deptMapper;
    private final SysPostMapper postMapper;

    public List<SysDept> deptTree() {
        List<SysDept> all = deptMapper.selectList(new LambdaQueryWrapper<SysDept>()
                .orderByAsc(SysDept::getSortOrder).orderByAsc(SysDept::getId));
        Map<Long, SysDept> map = new LinkedHashMap<>();
        all.stream().sorted(Comparator.comparing(SysDept::getSortOrder, Comparator.nullsLast(Integer::compareTo)))
                .forEach(d -> map.put(d.getId(), d));
        List<SysDept> roots = new ArrayList<>();
        for (SysDept dept : map.values()) {
            Long pid = dept.getParentId();
            if (pid != null && pid != 0 && map.containsKey(pid)) {
                map.get(pid).getChildren().add(dept);
            } else {
                roots.add(dept);
            }
        }
        return roots;
    }

    @Transactional
    public SysDept saveDept(Long id, DeptSaveRequest req) {
        if (req.getParentId() != null && id != null && req.getParentId().equals(id)) {
            throw BizException.badRequest("上级部门不能是自身");
        }
        if (id == null) {
            SysDept dept = new SysDept();
            dept.setTenantId(TenantContext.getTenantId());
            dept.setParentId(req.getParentId() == null ? 0L : req.getParentId());
            dept.setDeptName(req.getDeptName().trim());
            dept.setLeader(req.getLeader());
            dept.setPhone(req.getPhone());
            dept.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
            dept.setStatus(req.getStatus() == null ? 1 : req.getStatus());
            deptMapper.insert(dept);
            return dept;
        }
        SysDept dept = deptMapper.selectById(id);
        if (dept == null) {
            throw BizException.notFound("部门不存在");
        }
        dept.setParentId(req.getParentId() == null ? 0L : req.getParentId());
        dept.setDeptName(req.getDeptName().trim());
        dept.setLeader(req.getLeader());
        dept.setPhone(req.getPhone());
        dept.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        if (req.getStatus() != null) {
            dept.setStatus(req.getStatus());
        }
        deptMapper.updateById(dept);
        return dept;
    }

    @Transactional
    public void deleteDept(Long id) {
        SysDept dept = deptMapper.selectById(id);
        if (dept == null) {
            throw BizException.notFound("部门不存在");
        }
        Long children = deptMapper.selectCount(new LambdaQueryWrapper<SysDept>().eq(SysDept::getParentId, id));
        if (children != null && children > 0) {
            throw BizException.badRequest("存在下级部门，无法删除");
        }
        deptMapper.deleteById(id);
    }

    public List<SysPost> listPosts(String keyword) {
        return postMapper.selectList(new LambdaQueryWrapper<SysPost>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysPost::getPostName, keyword).or().like(SysPost::getPostCode, keyword))
                .orderByAsc(SysPost::getSortOrder).orderByAsc(SysPost::getId));
    }

    @Transactional
    public SysPost savePost(Long id, PostSaveRequest req) {
        long exists = postMapper.selectCount(new LambdaQueryWrapper<SysPost>()
                .eq(SysPost::getPostCode, req.getPostCode().trim())
                .ne(id != null, SysPost::getId, id));
        if (exists > 0) {
            throw BizException.conflict("岗位编码已存在");
        }
        if (id == null) {
            SysPost post = new SysPost();
            post.setTenantId(TenantContext.getTenantId());
            post.setPostCode(req.getPostCode().trim());
            post.setPostName(req.getPostName().trim());
            post.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
            post.setStatus(req.getStatus() == null ? 1 : req.getStatus());
            post.setRemark(req.getRemark());
            postMapper.insert(post);
            return post;
        }
        SysPost post = postMapper.selectById(id);
        if (post == null) {
            throw BizException.notFound("岗位不存在");
        }
        post.setPostCode(req.getPostCode().trim());
        post.setPostName(req.getPostName().trim());
        post.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        if (req.getStatus() != null) {
            post.setStatus(req.getStatus());
        }
        post.setRemark(req.getRemark());
        postMapper.updateById(post);
        return post;
    }

    @Transactional
    public void deletePost(Long id) {
        SysPost post = postMapper.selectById(id);
        if (post == null) {
            throw BizException.notFound("岗位不存在");
        }
        postMapper.deleteById(id);
    }
}
