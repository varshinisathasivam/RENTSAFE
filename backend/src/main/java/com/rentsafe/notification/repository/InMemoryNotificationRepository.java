package com.rentsafe.notification.repository;

import com.rentsafe.notification.model.AppNotification;
import com.rentsafe.notification.model.NotificationType;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryNotificationRepository implements NotificationRepository {

    private final ConcurrentHashMap<String, AppNotification> notificationsById = new ConcurrentHashMap<>();

    @Override
    public AppNotification save(AppNotification notification) {
        notificationsById.put(notification.id(), notification);
        return notification;
    }

    @Override
    public Optional<AppNotification> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(notificationsById.get(id));
    }

    @Override
    public List<AppNotification> findByTargetUserId(String targetUserId) {
        if (targetUserId == null) {
            return List.of();
        }
        return notificationsById.values().stream()
                .filter(n -> targetUserId.equals(n.targetUserId()))
                .toList();
    }

    @Override
    public boolean existsUnreadDuplicate(
            String targetUserId,
            NotificationType type,
            String title,
            String message,
            String entityId) {
        return notificationsById.values().stream()
                .anyMatch(n -> !n.read()
                        && Objects.equals(n.targetUserId(), targetUserId)
                        && n.type() == type
                        && Objects.equals(n.title(), title)
                        && Objects.equals(n.message(), message)
                        && Objects.equals(n.entityId(), entityId));
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && notificationsById.remove(id) != null;
    }

    public void clear() {
        notificationsById.clear();
    }
}
