package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.mapper.NotificationMapper;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 【代码分类】后端核心业务与智能服务层 —— 成员 3 负责
 * 【核心功能】站内通知发送与已读管理服务。
 * 支持按单用户发送、按角色群发（基于 dedupeKey 唯一索引实现幂等去重）、未读计数与全部已读。
 */
@Service
public class NotificationService {
    private final NotificationMapper notificationMapper;
    private final UserMapper userMapper;

    public NotificationService(NotificationMapper notificationMapper, UserMapper userMapper) {
        this.notificationMapper = notificationMapper;
        this.userMapper = userMapper;
    }

    public List<Map<String, Object>> list(UserPrincipal principal, boolean unreadOnly, int limit) {
        return notificationMapper.listForUser(principal.getId(), unreadOnly, Math.max(1, Math.min(limit, 100)));
    }

    public long unreadCount(UserPrincipal principal) {
        return notificationMapper.countUnread(principal.getId());
    }

    @Transactional
    public void markRead(Long id, UserPrincipal principal) {
        if (notificationMapper.existsForUser(id, principal.getId()) == 0) {
            throw new BusinessException(404, "通知不存在");
        }
        notificationMapper.markRead(id, principal.getId());
    }

    @Transactional
    public int markAllRead(UserPrincipal principal) {
        return notificationMapper.markAllRead(principal.getId());
    }

    public void notifyUser(Long userId,
                           Long orderId,
                           String type,
                           String title,
                           String content,
                           String dedupeKey) {
        notificationMapper.insert(userId, orderId, type, title, content, dedupeKey);
    }

    public void notifyRole(String role,
                           Long orderId,
                           String type,
                           String title,
                           String content,
                           String dedupePrefix) {
        for (Long userId : userMapper.listActiveUserIdsByRole(role)) {
            String dedupeKey = dedupePrefix == null ? null : dedupePrefix + ":" + userId;
            notifyUser(userId, orderId, type, title, content, dedupeKey);
        }
    }

    public void releaseDedupeByPrefix(String prefix) {
        notificationMapper.releaseDedupeByPrefix(prefix);
    }
}
