package com.rentsafe.auth.model;

public record NotificationPreferences(
        boolean inspectionReminders,
        boolean maintenanceUpdates,
        boolean rentalAlerts,
        boolean acknowledgementAlerts
) {
    public static NotificationPreferences defaults() {
        return new NotificationPreferences(true, true, true, true);
    }
}
