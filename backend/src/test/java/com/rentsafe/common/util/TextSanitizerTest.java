package com.rentsafe.common.util;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class TextSanitizerTest {

    @Test
    void shouldHandleNullBlankAndControlCharacters() {
        assertThat(TextSanitizer.sanitize(null, 50)).isEmpty();
        assertThat(TextSanitizer.sanitize("   \t\r\n  ", 50)).isEmpty();
        assertThat(TextSanitizer.sanitize("  hello\u0000world\u001F!\u007F  ", 50)).isEqualTo("helloworld!");
    }

    @Test
    void shouldTruncateAtMaxLengthAfterTrimAndStrip() {
        assertThat(TextSanitizer.sanitize("  abcdef  ", 4)).isEqualTo("abcd");
        assertThat(TextSanitizer.sanitize("ab\u0007cd", 4)).isEqualTo("abcd");
        assertThat(TextSanitizer.sanitize("hello", 0)).isEmpty();
    }

    @Test
    void shouldNormalizeEmailUsingRootLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            assertThat(TextSanitizer.normalizeEmail("  ADMIN@RentSafe.IO  ")).isEqualTo("admin@rentsafe.io");
            assertThat(TextSanitizer.normalizeEmail(null)).isEmpty();
        } finally {
            Locale.setDefault(original);
        }
    }
}
