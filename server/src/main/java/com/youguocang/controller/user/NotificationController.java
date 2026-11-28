package com.youguocang.controller.user;

import com.youguocang.common.ApiResult;
import com.youguocang.entity.Notification;
import com.youguocang.security.UserContext;
import com.youguocang.service.NotificationService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 买家站内消息：列表、未读数、单条已读、全部已读。
 */
@RestController
@RequestMapping("/api/user/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResult<List<Notification>> list() {
        return ApiResult.ok(notificationService.list(UserContext.requireUserId()));
    }

    @GetMapping("/unread-count")
    public ApiResult<Map<String, Object>> unreadCount() {
        return ApiResult.ok(Map.of("count", notificationService.unreadCount(UserContext.requireUserId())));
    }

    @PutMapping("/{id}/read")
    public ApiResult<Void> read(@PathVariable Long id) {
        notificationService.markRead(UserContext.requireUserId(), id);
        return ApiResult.ok(null);
    }

    @PutMapping("/read-all")
    public ApiResult<Void> readAll() {
        notificationService.markAllRead(UserContext.requireUserId());
        return ApiResult.ok(null);
    }
}
