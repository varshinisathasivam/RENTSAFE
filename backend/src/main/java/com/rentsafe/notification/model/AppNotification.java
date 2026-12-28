package com.rentsafe.notification.model;

import java.time.Instant;

/**
 * Per-user notification record. Each recipient receives their own isolated record
 * identified by {@code targetUserId} so read/delete actions never affect other users.
 * Persistence mapping is deferred until Teammate 2 confirms the database schema.
 */
public record AppNotification(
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
    public AppNotification markRead() {
        return new AppNotification(id, targetUserId, type, title, message, link, entityId, true, createdAt);
    }
}
