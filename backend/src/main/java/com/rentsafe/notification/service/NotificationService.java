package com.rentsafe.notification.service;

import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.repository.UserRepository;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.common.util.TextSanitizer;
import com.rentsafe.notification.dto.NotificationDto;
import com.rentsafe.notification.dto.UnreadCountDto;
import com.rentsafe.notification.model.AppNotification;
import com.rentsafe.notification.model.NotificationType;
import com.rentsafe.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * In-app per-user notification service.
 * Only trusted backend domain services may call {@link #push}; there is intentionally
 * no client-accessible notification creation endpoint.
 */
@Service
public class NotificationService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /**
     * Pushes a per-user notification if the user has not opted out and no identical
     * unread notification already exists.
     */
    public Optional<NotificationDto> push(
            String targetUserId,
            NotificationType type,
            String title,
            String message,
            String link,
            String entityId) {

        if (targetUserId == null || targetUserId.isBlank() || type == null) {
            return Optional.empty();
        }

        Optional<User> recipient = userRepository.findById(targetUserId);
        if (recipient.isPresent() && !isAllowedByPreferences(recipient.get().notificationPreferences(), type)) {
            return Optional.empty();
        }

        String cleanTitle = TextSanitizer.sanitize(title, 160);
        String cleanMessage = TextSanitizer.sanitize(message, 500);
        if (cleanTitle.isBlank() || cleanMessage.isBlank()) {
            return Optional.empty();
        }
        String cleanLink = (link == null || link.isBlank()) ? null : TextSanitizer.sanitize(link, 200);
        String cleanEntityId = (entityId == null || entityId.isBlank()) ? null : TextSanitizer.sanitize(entityId, 80);

        if (notificationRepository.existsUnreadDuplicate(
                targetUserId, type, cleanTitle, cleanMessage, cleanEntityId)) {
            return Optional.empty();
        }

        AppNotification notification = new AppNotification(
                "notif-" + UUID.randomUUID(),
                targetUserId,
                type,
                cleanTitle,
                cleanMessage,
                cleanLink,
                cleanEntityId,
                false,
                Instant.now()
        );

        return Optional.of(NotificationDto.from(notificationRepository.save(notification)));
    }

    public PagedResponse<NotificationDto> listForUser(
            String filter,
            int page,
            int size,
            AuthenticatedUser actor) {

        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        String normalizedFilter = (filter == null || filter.isBlank())
                ? "all"
                : filter.trim().toLowerCase(Locale.ROOT);

        List<NotificationDto> filtered = notificationRepository.findByTargetUserId(actor.id()).stream()
                .filter(n -> matchesFilter(n, normalizedFilter))
                .sorted(Comparator.comparing(AppNotification::createdAt).reversed())
                .map(NotificationDto::from)
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        return new PagedResponse<>(
                filtered.subList(fromIndex, toIndex),
                safePage,
                safeSize,
                totalElements,
                totalPages,
                "createdAt",
                "desc"
        );
    }

    public UnreadCountDto unreadCount(AuthenticatedUser actor) {
        long count = notificationRepository.findByTargetUserId(actor.id()).stream()
                .filter(n -> !n.read())
                .count();
        return new UnreadCountDto(count);
    }

    public NotificationDto markAsRead(String id, AuthenticatedUser actor) {
        AppNotification existing = requireOwnedNotification(id, actor);
        if (existing.read()) {
            return NotificationDto.from(existing);
        }
        return NotificationDto.from(notificationRepository.save(existing.markRead()));
    }

    public int markAllAsRead(AuthenticatedUser actor) {
        List<AppNotification> unread = notificationRepository.findByTargetUserId(actor.id()).stream()
                .filter(n -> !n.read())
                .toList();
        unread.forEach(n -> notificationRepository.save(n.markRead()));
        return unread.size();
    }

    public void delete(String id, AuthenticatedUser actor) {
        AppNotification existing = requireOwnedNotification(id, actor);
        notificationRepository.deleteById(existing.id());
    }

    private AppNotification requireOwnedNotification(String id, AuthenticatedUser actor) {
        return notificationRepository.findById(id)
                .filter(n -> actor.id().equals(n.targetUserId()))
                // Return 404 consistently so callers cannot enumerate other users' notification IDs.
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
    }

    private boolean isAllowedByPreferences(NotificationPreferences prefs, NotificationType type) {
        if (prefs == null) {
            return true;
        }
        return switch (type) {
            case INSPECTION -> prefs.inspectionReminders();
            case MAINTENANCE -> prefs.maintenanceUpdates();
            case RENTAL -> prefs.rentalAlerts();
            case ACKNOWLEDGEMENT -> prefs.acknowledgementAlerts();
            default -> true;
        };
    }

    private boolean matchesFilter(AppNotification notification, String filter) {
        return switch (filter) {
            case "all" -> true;
            case "unread" -> !notification.read();
            case "deposit" -> notification.type() == NotificationType.DEPOSIT;
            case "inspection" -> notification.type() == NotificationType.INSPECTION
                    || notification.type() == NotificationType.ACKNOWLEDGEMENT;
            case "evidence" -> notification.type() == NotificationType.EVIDENCE;
            case "maintenance" -> notification.type() == NotificationType.MAINTENANCE;
            case "rental" -> notification.type() == NotificationType.RENTAL;
            case "agreement" -> notification.type() == NotificationType.AGREEMENT;
            case "settlement" -> notification.type() == NotificationType.SETTLEMENT;
            case "system" -> notification.type() == NotificationType.SYSTEM;
            default -> throw new BadRequestException("Unsupported notification filter: " + filter);
        };
    }
}
