package com.glowdesk.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.system.entity.SysNotification;
import com.glowdesk.modules.system.mapper.SysNotificationMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final SysNotificationMapper notificationMapper;

    /**
     * 发送站内通知（userId 为空表示租户内广播），支持在定时任务等无上下文线程中调用
     */
    @Transactional
    public void send(Long tenantId, Long userId, String title, String content, String type, String link) {
        if (tenantId == null) {
            return;
        }
        SysNotification n = new SysNotification();
        n.setTenantId(tenantId);
        n.setUserId(userId);
        n.setTitle(title);
        n.setContent(content);
        n.setType(type == null ? "SYSTEM" : type);
        n.setLink(link);
        n.setReadFlag(false);
        n.setCreatedAt(TimeUtils.now());
        notificationMapper.insert(n);
    }

    public Map<String, Object> list() {
        Long userId = TenantContext.getUserId();
        List<SysNotification> list = notificationMapper.selectList(new LambdaQueryWrapper<SysNotification>()
                .and(w -> w.isNull(SysNotification::getUserId).or().eq(SysNotification::getUserId, userId))
                .orderByDesc(SysNotification::getCreatedAt)
                .last("LIMIT 50"));
        Long unread = notificationMapper.selectCount(new LambdaQueryWrapper<SysNotification>()
                .eq(SysNotification::getReadFlag, false)
                .and(w -> w.isNull(SysNotification::getUserId).or().eq(SysNotification::getUserId, userId)));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", list);
        result.put("unread", unread == null ? 0 : unread);
        return result;
    }

    @Transactional
    public void markRead(Long id) {
        Long userId = TenantContext.getUserId();
        notificationMapper.update(null, new LambdaUpdateWrapper<SysNotification>()
                .eq(SysNotification::getId, id)
                .and(w -> w.isNull(SysNotification::getUserId).or().eq(SysNotification::getUserId, userId))
                .set(SysNotification::getReadFlag, true));
    }

    @Transactional
    public void markAllRead() {
        Long userId = TenantContext.getUserId();
        notificationMapper.update(null, new LambdaUpdateWrapper<SysNotification>()
                .eq(SysNotification::getReadFlag, false)
                .and(w -> w.isNull(SysNotification::getUserId).or().eq(SysNotification::getUserId, userId))
                .set(SysNotification::getReadFlag, true));
    }
}
