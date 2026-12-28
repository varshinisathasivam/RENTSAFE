package com.rentsafe.evidence.storage;

import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalEvidenceStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldStoreLoadAndDeleteExactBytesUsingUuidKey() {
        LocalEvidenceStorageService service = new LocalEvidenceStorageService(tempDir.toString());
        byte[] content = new byte[]{1, 2, 3, 4, 5, 6, 7, 8};

        String key = service.store(content, "png");
        assertThat(key).matches("^[a-f0-9\\-]{36}\\.png$");
        assertThat(Files.exists(tempDir.resolve(key))).isTrue();
        assertThat(service.load(key)).isEqualTo(content);

        service.delete(key);
        assertThat(Files.exists(tempDir.resolve(key))).isFalse();
        // Deleting again is idempotent.
        service.delete(key);
    }

    @Test
    void shouldRejectUnsupportedExtensionAndMissingFile() {
        LocalEvidenceStorageService service = new LocalEvidenceStorageService(tempDir.toString());

        assertThatThrownBy(() -> service.store(new byte[]{1}, "svg"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.store(new byte[]{1}, "exe"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.load("11111111-1111-1111-1111-111111111111.png"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"../secret.png", "..\\secret.png", "not-a-uuid.png", "11111111-1111-1111-1111-111111111111.svg", ""})
    void shouldRejectPathTraversalAndInvalidKeys(String badKey) {
        LocalEvidenceStorageService service = new LocalEvidenceStorageService(tempDir.toString());

        assertThatThrownBy(() -> service.load(badKey))
                .isInstanceOf(BadRequestException.class);
        // Invalid delete keys must safely no-op without touching the filesystem.
        service.delete(badKey);
    }
}
