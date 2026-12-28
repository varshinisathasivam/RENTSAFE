package com.rentsafe.auth.model;

public record PrivacySettings(
        boolean sharePhoneWithCounterparty,
        boolean stripExifWarningAcknowledged,
        String activityVisibility
) {
    public static PrivacySettings defaults() {
        return new PrivacySettings(true, false, "team");
    }
}
