package com.rentsafe.notification.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.notification.dto.NotificationDto;
import com.rentsafe.notification.dto.UnreadCountDto;
import com.rentsafe.notification.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Per-user notification endpoints.
 * Intentionally exposes NO POST/create endpoint so clients cannot spoof notifications.
 */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<PagedResponse<NotificationDto>> list(
            @RequestParam(defaultValue = "all") String filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(notificationService.listForUser(filter, page, size, actor));
    }

    @GetMapping("/unread-count")
    public ApiResponse<UnreadCountDto> unreadCount(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(notificationService.unreadCount(actor));
    }

    @PatchMapping("/{id}/read")
    public ApiResponse<NotificationDto> markAsRead(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(notificationService.markAsRead(id, actor), "Notification marked as read.");
    }

    @PatchMapping("/read-all")
    public ApiResponse<Integer> markAllAsRead(@AuthenticationPrincipal AuthenticatedUser actor) {
        int updated = notificationService.markAllAsRead(actor);
        return ApiResponse.ok(updated, "All notifications marked as read.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Boolean> delete(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        notificationService.delete(id, actor);
        return ApiResponse.ok(true, "Notification deleted.");
    }
}
