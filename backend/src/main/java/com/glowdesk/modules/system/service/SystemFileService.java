package com.glowdesk.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.config.GlowDeskProperties;
import com.glowdesk.modules.system.entity.SysFile;
import com.glowdesk.modules.system.mapper.SysFileMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemFileService {

    private final SysFileMapper fileMapper;
    private final GlowDeskProperties properties;

    @Transactional
    public SysFile upload(MultipartFile file, String bizType) {
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("请选择要上传的文件");
        }
        if (file.getSize() > properties.getUpload().getMaxSize()) {
            throw BizException.badRequest("文件大小超出限制（最大 " + (properties.getUpload().getMaxSize() / 1024 / 1024) + "MB）");
        }
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        if (original.contains("..") || original.contains("/") || original.contains("\\")) {
            throw BizException.badRequest("文件名不合法");
        }
        String ext = "";
        int idx = original.lastIndexOf('.');
        if (idx >= 0) {
            ext = original.substring(idx + 1).toLowerCase(Locale.ROOT);
        }
        if (!properties.getUpload().allowedExtSet().contains(ext)) {
            throw BizException.badRequest("不支持的文件类型: " + ext);
        }
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw BizException.forbidden("仅租户用户可上传业务文件");
        }
        String month = LocalDate.now(TimeUtils.ZONE).format(DateTimeFormatter.ofPattern("yyyyMM"));
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        String relative = tenantId + "/" + month + "/" + storedName;
        Path baseDir = Paths.get(properties.getUpload().getDir()).toAbsolutePath().normalize();
        Path target = baseDir.resolve(relative).normalize();
        if (!target.startsWith(baseDir)) {
            throw BizException.badRequest("文件路径不合法");
        }
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target.toFile());
        } catch (IOException ex) {
            log.error("保存上传文件失败", ex);
            throw new BizException(500, "文件保存失败");
        }
        SysFile entity = new SysFile();
        entity.setTenantId(tenantId);
        entity.setFileName(storedName);
        entity.setOriginalName(original.length() > 200 ? original.substring(0, 200) : original);
        entity.setFilePath(target.toString());
        entity.setFileUrl("/uploads/" + relative);
        entity.setFileSize(file.getSize());
        entity.setContentType(file.getContentType());
        entity.setBizType(bizType);
        entity.setUploaderId(TenantContext.getUserId());
        fileMapper.insert(entity);
        return entity;
    }

    public PageResult<SysFile> page(String keyword, String bizType, long page, long size) {
        LambdaQueryWrapper<SysFile> wrapper = new LambdaQueryWrapper<SysFile>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysFile::getOriginalName, keyword)
                        .or().like(SysFile::getBizType, keyword))
                .eq(StringUtils.hasText(bizType), SysFile::getBizType, bizType)
                .orderByDesc(SysFile::getCreatedAt);
        Page<SysFile> result = fileMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        return PageResult.of(result);
    }

    @Transactional
    public void delete(Long id) {
        SysFile file = fileMapper.selectById(id);
        if (file == null) {
            throw BizException.notFound("文件不存在");
        }
        try {
            Files.deleteIfExists(Paths.get(file.getFilePath()));
        } catch (Exception ex) {
            log.warn("删除物理文件失败: {}", ex.getMessage());
        }
        fileMapper.deleteById(id);
    }
}
