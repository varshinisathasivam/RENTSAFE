package com.rentsafe.notification.repository;

import com.rentsafe.notification.model.AppNotification;
import com.rentsafe.notification.model.NotificationType;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for per-user notifications.
 * Replaced with a Spring Data JPA adapter once Teammate 2 confirms the database schema.
 */
public interface NotificationRepository {

    AppNotification save(AppNotification notification);

    Optional<AppNotification> findById(String id);

    List<AppNotification> findByTargetUserId(String targetUserId);

    boolean existsUnreadDuplicate(
            String targetUserId,
            NotificationType type,
            String title,
            String message,
            String entityId);

    boolean deleteById(String id);
}
