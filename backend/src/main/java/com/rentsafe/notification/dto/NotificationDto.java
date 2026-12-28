package com.rentsafe.notification.dto;

import com.rentsafe.notification.model.AppNotification;
import com.rentsafe.notification.model.NotificationType;

import java.time.Instant;

public record NotificationDto(
        String id,
        String targetUserId,
        NotificationType type,
        String title,
        String message,
        String link,
        String entityId,
        boolean read,
        Instant createdAt
) {
    public static NotificationDto from(AppNotification notification) {
        return new NotificationDto(
                notification.id(),
                notification.targetUserId(),
                notification.type(),
                notification.title(),
                notification.message(),
                notification.link(),
                notification.entityId(),
                notification.read(),
                notification.createdAt()
        );
    }
}
