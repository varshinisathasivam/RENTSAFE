package com.rentsafe.evidence.storage;

import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Filesystem implementation of {@link EvidenceStorageService}.
 * Uses strictly server-generated UUID storage keys and normalizes/validates every resolved path
 * against the configured base directory to prevent path traversal attacks.
 * <p>
 * NOTE: Local files persist across application restarts, whereas in-memory metadata in
 * {@code InMemoryEvidenceRepository} does not. Orphaned files may remain on restart until
 * persistent database metadata is integrated with Teammate 2.
 */
@Service
public class LocalEvidenceStorageService implements EvidenceStorageService {

    private static final Pattern SAFE_KEY_PATTERN = Pattern.compile("^[a-f0-9\\-]{36}\\.(jpg|png|webp|gif)$");

    private final Path baseDir;

    public LocalEvidenceStorageService(
            @Value("${app.evidence.storage-dir:${java.io.tmpdir}/rentsafe-evidence}") String storageDir) {
        this.baseDir = Path.of(storageDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.baseDir);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to initialize evidence storage directory.", ex);
        }
    }

    @Override
    public String store(byte[] content, String safeExtension) {
        if (safeExtension == null || !safeExtension.matches("^(jpg|png|webp|gif)$")) {
            throw new BadRequestException("Unsupported file extension.");
        }
        String storageKey = UUID.randomUUID() + "." + safeExtension;
        Path target = resolveSafePath(storageKey);
        try {
            Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return storageKey;
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to store evidence file.", ex);
        }
    }

    @Override
    public byte[] load(String storageKey) {
        Path target = resolveSafePath(storageKey);
        if (!Files.exists(target)) {
            throw new ResourceNotFoundException("Evidence file not found.");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to read evidence file.", ex);
        }
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || !SAFE_KEY_PATTERN.matcher(storageKey).matches()) {
            return;
        }
        Path target = resolveSafePath(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to delete evidence file.", ex);
        }
    }

    Path resolveSafePath(String storageKey) {
        if (storageKey == null || !SAFE_KEY_PATTERN.matcher(storageKey).matches()) {
            throw new BadRequestException("Invalid evidence storage key.");
        }
        Path resolved = baseDir.resolve(storageKey).normalize();
        if (!resolved.startsWith(baseDir)) {
            throw new BadRequestException("Invalid storage path.");
        }
        return resolved;
    }

    public Path getBaseDir() {
        return baseDir;
    }
}
