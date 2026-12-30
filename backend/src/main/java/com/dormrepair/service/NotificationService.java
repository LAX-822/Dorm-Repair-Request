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
 * 【代码分类】后端核心业务与智能服务层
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

    /** 查询当前用户的站内通知列表（limit 限制在 1~100 之间防止一次拉取过多） */
    public List<Map<String, Object>> list(UserPrincipal principal, boolean unreadOnly, int limit) {
        return notificationMapper.listForUser(principal.getId(), unreadOnly, Math.max(1, Math.min(limit, 100)));
    }

    /** 统计当前用户的未读通知条数，供前端顶部通知铃铛角标轮询 */
    public long unreadCount(UserPrincipal principal) {
        return notificationMapper.countUnread(principal.getId());
    }

    /** 将单条通知标记为已读（先校验归属权防止越权修改他人通知） */
    @Transactional
    public void markRead(Long id, UserPrincipal principal) {
        if (notificationMapper.existsForUser(id, principal.getId()) == 0) {
            throw new BusinessException(404, "通知不存在");
        }
        notificationMapper.markRead(id, principal.getId());
    }

    /** 一键将当前用户的全部未读通知标记为已读，返回本次更新条数 */
    @Transactional
    public int markAllRead(UserPrincipal principal) {
        return notificationMapper.markAllRead(principal.getId());
    }

    /** 向指定用户发送通知；传入 dedupeKey 时结合数据库唯一索引实现幂等去重 */
    public void notifyUser(Long userId,
                           Long orderId,
                           String type,
                           String title,
                           String content,
                           String dedupeKey) {
        notificationMapper.insert(userId, orderId, type, title, content, dedupeKey);
    }

    /** 向指定角色下的全部启用用户群发通知（如提醒全部管理员处理新工单或 SLA 超时） */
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

    /** 释放指定前缀的去重键（如改密或重派后允许再次触发同类通知） */
    public void releaseDedupeByPrefix(String prefix) {
        notificationMapper.releaseDedupeByPrefix(prefix);
    }
}
