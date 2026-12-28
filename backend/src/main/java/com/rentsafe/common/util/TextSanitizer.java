package com.rentsafe.common.util;

import java.util.Locale;

/**
 * Input sanitization helpers matching {@code web/src/utils/validation.ts}.
 */
public final class TextSanitizer {

    private TextSanitizer() {
    }

    public static String sanitize(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replaceAll("[\\u0000-\\u001F\\u007F]", "").trim();
        return cleaned.length() > maxLength ? cleaned.substring(0, maxLength) : cleaned;
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
