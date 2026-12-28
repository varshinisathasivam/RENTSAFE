package com.rentsafe.notification.service;

import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.notification.dto.NotificationDto;
import com.rentsafe.notification.model.NotificationType;
import com.rentsafe.notification.repository.InMemoryNotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationServiceTest {

    private NotificationService notificationService;
    private InMemoryUserRepository userRepo;

    private final AuthenticatedUser userA = new AuthenticatedUser("usr-a", "a@test.local", UserRole.TENANT, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser userB = new AuthenticatedUser("usr-b", "b@test.local", UserRole.TENANT, "t2", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        userRepo = new InMemoryUserRepository();
        notificationService = new NotificationService(new InMemoryNotificationRepository(), userRepo);

        userRepo.save(new User("usr-a", "User A", "a@test.local", "h", UserRole.TENANT, "IN", "+91", "9876543210",
                null, "", Instant.now(), NotificationPreferences.defaults(), PrivacySettings.defaults()));
        userRepo.save(new User("usr-b", "User B", "b@test.local", "h", UserRole.TENANT, "IN", "+91", "9876543211",
                null, "", Instant.now(), new NotificationPreferences(true, false, true, true), PrivacySettings.defaults()));
    }

    @Test
    void shouldPushDeduplicateUnreadAndRespectPreferences() {
        Optional<NotificationDto> first = notificationService.push(
                "usr-a", NotificationType.MAINTENANCE, "Leak Reported", "Kitchen sink", "/maintenance", "maint-1");
        assertThat(first).isPresent();

        // Duplicate unread notification prevented
        Optional<NotificationDto> dup = notificationService.push(
                "usr-a", NotificationType.MAINTENANCE, "Leak Reported", "Kitchen sink", "/maintenance", "maint-1");
        assertThat(dup).isEmpty();

        // User B opted out of maintenanceUpdates
        Optional<NotificationDto> optedOut = notificationService.push(
                "usr-b", NotificationType.MAINTENANCE, "Leak Reported", "Kitchen sink", "/maintenance", "maint-1");
        assertThat(optedOut).isEmpty();

        // System notification still delivered to User B
        Optional<NotificationDto> system = notificationService.push(
                "usr-b", NotificationType.SYSTEM, "Security Notice", "Password updated", "/profile", "usr-b");
        assertThat(system).isPresent();
    }

    @Test
    void shouldRespectInspectionRentalAndAcknowledgementPreferenceOptOuts() {
        userRepo.save(new User("usr-optout", "Opt Out", "opt@test.local", "h", UserRole.TENANT, "IN", "+91", "9000000099",
                null, "", Instant.now(), new NotificationPreferences(false, false, false, false), PrivacySettings.defaults()));

        assertThat(notificationService.push("usr-optout", NotificationType.INSPECTION, "T1", "M1", "/inspections", "i1")).isEmpty();
        assertThat(notificationService.push("usr-optout", NotificationType.RENTAL, "T2", "M2", "/rentals", "r1")).isEmpty();
        assertThat(notificationService.push("usr-optout", NotificationType.ACKNOWLEDGEMENT, "T3", "M3", "/acknowledgements", "a1")).isEmpty();
        assertThat(notificationService.push("usr-optout", NotificationType.MAINTENANCE, "T4", "M4", "/maintenance", "m1")).isEmpty();
        assertThat(notificationService.push("usr-optout", NotificationType.SYSTEM, "T5", "M5", "/profile", "s1")).isPresent();
    }

    @Test
    void shouldEnforcePerUserIsolationOnReadMarkAndDelete() {
        NotificationDto notifA = notificationService.push(
                "usr-a", NotificationType.RENTAL, "Lease Ready", "Unit 101", "/rentals", "rent-1").orElseThrow();
        notificationService.push(
                "usr-b", NotificationType.RENTAL, "Other Lease", "Unit 202", "/rentals", "rent-2");

        // User B cannot mark read or delete User A's notification (consistent 404)
        assertThatThrownBy(() -> notificationService.markAsRead(notifA.id(), userB))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> notificationService.delete(notifA.id(), userB))
                .isInstanceOf(ResourceNotFoundException.class);

        // User A marks own notification read without affecting User B
        NotificationDto read = notificationService.markAsRead(notifA.id(), userA);
        assertThat(read.read()).isTrue();
        assertThat(notificationService.unreadCount(userA).unreadCount()).isZero();
        assertThat(notificationService.unreadCount(userB).unreadCount()).isEqualTo(1);

        // Mark all as read & delete
        assertThat(notificationService.markAllAsRead(userB)).isEqualTo(1);
        assertThat(notificationService.unreadCount(userB).unreadCount()).isZero();

        notificationService.delete(notifA.id(), userA);
        assertThat(notificationService.listForUser("all", 0, 10, userA).totalElements()).isZero();
    }

    @Test
    void shouldFilterAndPaginateNotifications() {
        notificationService.push("usr-a", NotificationType.MAINTENANCE, "M1", "Msg1", "/maintenance", "m1");
        notificationService.push("usr-a", NotificationType.RENTAL, "R1", "Msg2", "/rentals", "r1");
        NotificationDto insp = notificationService.push("usr-a", NotificationType.INSPECTION, "I1", "Msg3", "/inspections", "i1").orElseThrow();
        notificationService.markAsRead(insp.id(), userA);

        PagedResponse<NotificationDto> unread = notificationService.listForUser("unread", 0, 10, userA);
        assertThat(unread.totalElements()).isEqualTo(2);

        PagedResponse<NotificationDto> maint = notificationService.listForUser("maintenance", 0, 10, userA);
        assertThat(maint.totalElements()).isEqualTo(1);

        PagedResponse<NotificationDto> outOfRange = notificationService.listForUser("all", 5, 1, userA);
        assertThat(outOfRange.items()).isEmpty();
        assertThat(outOfRange.totalElements()).isEqualTo(3);

        assertThatThrownBy(() -> notificationService.listForUser("invalid", 0, 10, userA))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldIgnoreInvalidOrBlankNotificationsAndBeIdempotentOnMarkAsRead() {
        assertThat(notificationService.push(null, NotificationType.SYSTEM, "T", "M", null, null)).isEmpty();
        assertThat(notificationService.push("usr-a", null, "T", "M", null, null)).isEmpty();
        assertThat(notificationService.push("usr-a", NotificationType.SYSTEM, "   ", "M", null, null)).isEmpty();
        assertThat(notificationService.push("usr-a", NotificationType.SYSTEM, "T", "", null, null)).isEmpty();

        NotificationDto n = notificationService.push(
                "usr-a", NotificationType.SETTLEMENT, "Settled", "Refund calculated", "/settlements", "s1").orElseThrow();
        NotificationDto firstRead = notificationService.markAsRead(n.id(), userA);
        NotificationDto secondRead = notificationService.markAsRead(n.id(), userA);
        assertThat(firstRead.read()).isTrue();
        assertThat(secondRead.read()).isTrue();
        assertThat(notificationService.listForUser("settlement", 0, 10, userA).totalElements()).isEqualTo(1);
    }
}
