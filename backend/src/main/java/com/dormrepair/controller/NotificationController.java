package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 【代码分类】后端接口层（REST Controller）—— 成员 2 负责
 * 【核心功能】站内通知消息接口，挂载 /api/notifications。
 * 提供：当前用户通知列表查询、未读总数角标查询、单条标记已读与一键全部已读。
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "50") int limit) {
        return ApiResponse.success(notificationService.list(principal, unreadOnly, limit));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(notificationService.unreadCount(principal));
    }

    @PatchMapping("/{id}/read")
    public ApiResponse<Void> markRead(@PathVariable Long id,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        notificationService.markRead(id, principal);
        return ApiResponse.success("通知已标记为已读", null);
    }

    @PatchMapping("/read-all")
    public ApiResponse<Integer> markAllRead(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("全部通知已标记为已读", notificationService.markAllRead(principal));
    }
}
